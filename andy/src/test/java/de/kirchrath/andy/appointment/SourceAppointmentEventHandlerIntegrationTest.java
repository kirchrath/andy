package de.kirchrath.andy.appointment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentSource;
import de.kirchrath.andy.appointment.data.entity.AppointmentStatus;
import de.kirchrath.andy.appointment.data.repository.AppointmentRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
class SourceAppointmentEventHandlerIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private AppointmentRepository appointmentRepository;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatTheAppointmentsOfACalendarShouldBeCreatedChangedProtectedAndCancelled() {
        // given
        var id = UUID.randomUUID();
        var sourceId = UUID.randomUUID();
        var unknown = UUID.randomUUID();
        var other = UUID.randomUUID();

        // when the consumer is ready and the appointment is created, delivered again with the same revision and changed
        await().atMost(TIMEOUT).pollInterval(Duration.ofSeconds(1)).untilAsserted(() -> {
            send(id, event(id, sourceId, 1, "Dentist", "2026-12-08T10:00:00Z", "2026-12-08T11:00:00Z", false));
            assertThat(revisionOf(id)).isEqualTo(1L);
        });
        send(unknown, deleted(unknown, sourceId, 1));
        send(id, event(id, sourceId, 1, "Ignored", "2026-12-08T10:00:00Z", "2026-12-08T11:00:00Z", false));
        await().during(Duration.ofSeconds(2)).atMost(TIMEOUT)
                .untilAsserted(() -> assertThat(find(id).title()).isEqualTo("Dentist"));
        send(id, event(id, sourceId, 2, "Dentist 2", "2026-12-08T12:00:00Z", "2026-12-08T13:00:00Z", false));
        send(other, event(other, sourceId, 1, "Holiday", "2026-12-09T00:00:00Z", "2026-12-10T00:00:00Z", true));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisionOf(id)).isEqualTo(2L));
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(count()).isEqualTo(2));
        assertThat(find(id)).extracting(Appointment::source, Appointment::sourceId, Appointment::originSourceId,
                Appointment::title, Appointment::location, Appointment::description, Appointment::status,
                Appointment::edited)
                .containsExactly(AppointmentSource.CALENDAR, id, sourceId, "Dentist 2", "Main street", "Checkup",
                        AppointmentStatus.SCHEDULED, false);
        assertThat(find(id).effectiveEnd()).isEqualTo("2026-12-08T13:00:00Z");
        assertThat(find(other).allDay()).isTrue();
        assertThat(find(other).effectiveEnd()).isEqualTo("2026-12-11T00:00:00Z");

        // when a member edited it, the source changes it and then deletes it
        context.runInTenant(tenantId, () -> appointmentRepository.save(find(id).toBuilder().edited(true).build()));
        send(id, event(id, sourceId, 3, "Overwritten", "2026-12-08T12:00:00Z", "2026-12-08T13:00:00Z", false));
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisionOf(id)).isEqualTo(3L));
        assertThat(find(id).title()).isEqualTo("Dentist 2");
        send(id, deleted(id, sourceId, 4));
        send(id, deleted(id, sourceId, 5));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisionOf(id)).isEqualTo(5L));
        assertThat(find(id).status()).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(find(id).cancelledDate()).isNotNull();

        // when the source brings an unedited cancelled appointment back
        send(other, deleted(other, sourceId, 2));
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(find(other).status()).isEqualTo(AppointmentStatus.CANCELLED));
        send(other, event(other, sourceId, 3, "Holiday", "2026-12-09T00:00:00Z", "2026-12-10T00:00:00Z", true));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(find(other).status()).isEqualTo(AppointmentStatus.SCHEDULED));
        assertThat(find(other).cancelledDate()).isNull();
        assertThat(count()).isEqualTo(2);
    }

    private Appointment find(UUID id) {
        return context.callInTenant(tenantId, () -> appointmentRepository.findById(id)).orElseThrow();
    }

    private Long revisionOf(UUID id) {
        return context.callInTenant(tenantId, () -> appointmentRepository.findById(id)).map(Appointment::sourceRevision)
                .orElse(null);
    }

    private long count() {
        return context.callInTenant(tenantId, () -> appointmentRepository.count());
    }

    private static String event(UUID id, UUID sourceId, int revision, String title, String start, String end, boolean allDay) {
        return """
                {"id": "%s", "sourceId": "%s", "revision": %d, "deleted": false, "title": "%s", "start": "%s",
                 "end": "%s", "allDay": %s, "location": "Main street", "description": "Checkup"}"""
                .formatted(id, sourceId, revision, title, start, end, allDay);
    }

    private static String deleted(UUID id, UUID sourceId, int revision) {
        return """
                {"id": "%s", "sourceId": "%s", "revision": %d, "deleted": true, "allDay": false}""".formatted(id, sourceId, revision);
    }

    private void send(UUID key, String json) {
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                        String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));
        var record = new ProducerRecord<>("andy_source_appointment", key, json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("andy-user", "user-sub".getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }
}
