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
class AnalysisAppointmentEventHandlerIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private de.kirchrath.andy.appointment.services.AppointmentDomainService domainService;

    @Autowired
    private de.kirchrath.andy.appointment.services.AppointmentTags appointmentTags;

    @Autowired
    private org.springframework.transaction.support.TransactionTemplate transactionTemplate;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatAnAppointmentOfTheAnalysisDeliveredTwiceShouldResultIntoOneScheduledAppointmentOfTheInput() {
        // given
        var id = UUID.randomUUID();
        var inputId = UUID.randomUUID();
        var otherId = UUID.randomUUID();
        var sourceId = UUID.randomUUID();
        var project = UUID.randomUUID();
        var json = """
                {"id": "%s", "inputId": "%s", "title": "Dentist", "start": "2026-12-08T10:00:00Z",
                 "end": "2026-12-08T11:00:00Z", "allDay": false, "location": "Main street", "description": "Checkup",
                 "tags": ["Health", "#health", "Care"], "projectId": "%s"}"""
                .formatted(id, inputId, project);
        var allDay = """
                {"id": "%s", "inputId": "%s", "title": "Holiday", "start": "2026-12-09T00:00:00Z",
                 "end": "2026-12-08T00:00:00Z", "allDay": true,
                 "origin": {"sourceId": "%s", "from": "a@andy.test", "subject": "Hi"}}""".formatted(otherId, inputId, sourceId);

        // when
        send(id, json);
        send(id, json);
        send(UUID.randomUUID(), allDay);

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(count()).isEqualTo(2));
        var appointment = context.callInTenant(tenantId, () -> appointmentRepository.findById(id)).orElseThrow();
        assertThat(appointment).extracting(Appointment::source, Appointment::sourceId, Appointment::title,
                Appointment::location, Appointment::description, Appointment::status, Appointment::allDay,
                Appointment::edited)
                .containsExactly(AppointmentSource.MANUAL, inputId, "Dentist", "Main street", "Checkup",
                        AppointmentStatus.SCHEDULED, false, false);
        assertThat(context.callInTenant(tenantId, () -> tagsOf(appointment))).containsExactly("care", "health");
        assertThat(appointment.start()).isEqualTo("2026-12-08T10:00:00Z");
        assertThat(appointment.effectiveEnd()).isEqualTo("2026-12-08T11:00:00Z");
        var holiday = context.callInTenant(tenantId, () -> appointmentRepository.findAll()).stream()
                .filter(found -> found.title().equals("Holiday")).findFirst().orElseThrow();
        assertThat(holiday.end()).isNull();
        assertThat(holiday.effectiveEnd()).isEqualTo("2026-12-10T00:00:00Z");
        assertThat(appointment.projectId()).isEqualTo(project);
        var fromMail = context.callInTenant(tenantId, () -> appointmentRepository.findById(otherId)).orElseThrow();
        assertThat(fromMail.source()).isEqualTo(AppointmentSource.MAIL);
        assertThat(fromMail.originSourceId()).isEqualTo(sourceId);
        assertThat(fromMail.originFrom()).isEqualTo("a@andy.test");
        assertThat(fromMail.originSubject()).isEqualTo("Hi");
        assertThat(appointment.source()).isEqualTo(AppointmentSource.MANUAL);
        assertThat(appointment.originSourceId()).isNull();
        assertThat(count()).isEqualTo(2);
    }

    @Test
    void thatAnAppointmentWithTheTitleAndTheStartOfAnExistingOneShouldNotBeCreatedAgain() {
        // given
        var start = java.time.OffsetDateTime.parse("2026-12-08T10:00:00Z");
        var first = new de.kirchrath.andy.analysis.api.AnalysisAppointmentEventDto(UUID.randomUUID(), UUID.randomUUID(), "user-sub",
                "Birthday of Anna", start, null, false, null, null, java.util.List.of(), null, null);
        var again = new de.kirchrath.andy.analysis.api.AnalysisAppointmentEventDto(UUID.randomUUID(), UUID.randomUUID(), "user-sub",
                "BIRTHDAY OF ANNA", start, null, false, null, null, java.util.List.of(), null, null);
        var later = new de.kirchrath.andy.analysis.api.AnalysisAppointmentEventDto(UUID.randomUUID(), UUID.randomUUID(), "user-sub",
                "Birthday of Anna", start.plusYears(1), null, false, null, null, java.util.List.of(), null, null);

        // when
        context.runInTenant(tenantId, () -> {
            domainService.createFromAnalysis(first);
            domainService.createFromAnalysis(again);
            domainService.createFromAnalysis(later);
        });

        // then
        assertThat(count()).isEqualTo(2);
    }

    private java.util.List<String> tagsOf(Appointment appointment) {
        return transactionTemplate.execute(status -> appointmentTags.load(appointment).tags());
    }

    private long count() {
        return context.callInTenant(tenantId, () -> appointmentRepository.count());
    }

    private void send(UUID key, String json) {
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                        String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));
        var record = new ProducerRecord<>("andy_analysis_appointment", key, json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("andy-user", "user-sub".getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }
}
