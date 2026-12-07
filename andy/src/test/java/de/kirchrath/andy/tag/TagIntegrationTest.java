package de.kirchrath.andy.tag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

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
import de.kirchrath.andy.platform.api.KnownTags;
import de.kirchrath.andy.tag.services.TagApplicationService;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
class TagIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final OffsetDateTime T0 = OffsetDateTime.parse("2026-12-01T10:00:00Z");

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private KnownTags knownTags;

    @Autowired
    private TagApplicationService applicationService;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatTagsOfTheEventsOfTasksAppointmentsAndNotesShouldBeKnownNewestFirst() {
        // given
        var audit = """
                "audit": {"createdDate": "%1$s", "lastModifiedDate": "%1$s", "createdBy": "u", "lastModifiedBy": "u",
                 "version": 0}""";

        // when
        send("andy_task_task", """
                {"id": "%s", %s, "data": {"title": "T", "priority": "LOW", "status": "OPEN", "source": "MANUAL",
                 "edited": false, "tags": ["home"]}}""".formatted(UUID.randomUUID(), audit.formatted(T0)));
        send("andy_appointment_appointment", """
                {"id": "%s", %s, "data": {"title": "A", "start": "2026-12-08T10:00:00Z", "allDay": false,
                 "status": "SCHEDULED", "source": "MANUAL", "edited": false, "tags": ["health"]}}"""
                .formatted(UUID.randomUUID(), audit.formatted(T0.plusHours(1))));
        send("andy_note_note", """
                {"id": "%s", %s, "data": {"title": "N", "summary": "S", "status": "ACTIVE", "source": "MANUAL",
                 "edited": false, "tags": ["ideas", "home"]}}""".formatted(UUID.randomUUID(), audit.formatted(T0.plusHours(2))));

        // then
        await().atMost(TIMEOUT).untilAsserted(
                () -> assertThat(newest()).containsExactly("home", "ideas", "health"));
    }

    @Test
    void thatALaterUseShouldMoveATagToTheFrontAndAnEarlierOneShouldChangeNothing() {
        // given
        learn(List.of("old", "new"), T0);

        // when
        learn(List.of("old"), T0.plusDays(1));
        learn(List.of("new"), T0.minusDays(1));
        learn(List.of(), T0.plusDays(2));
        learn(null, T0.plusDays(2));

        // then
        assertThat(newest()).containsExactly("old", "new");
    }

    @Test
    void thatAtMostTheFiftyLatestTagsShouldBeKnown() {
        // given
        IntStream.range(0, 60).forEach(index -> learn(List.of("tag" + index), T0.plusMinutes(index)));

        // when
        var known = newest();

        // then
        assertThat(known).hasSize(50).first().isEqualTo("tag59");
        assertThat(known).last().isEqualTo("tag10");
    }

    private List<String> newest() {
        return context.callInTenant(tenantId, knownTags::newest);
    }

    private void learn(List<String> names, OffsetDateTime usedAt) {
        context.runInTenant(tenantId, () -> applicationService.learn(names, usedAt));
    }

    private void send(String topic, String json) {
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                        String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));
        var record = new ProducerRecord<>(topic, UUID.randomUUID(), json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("andy-user", "user-sub".getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }
}
