package de.kirchrath.andy.alert.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import de.kirchrath.andy.alert.config.TestcontainersConfig;
import de.kirchrath.andy.alert.data.entity.AlertSeverity;
import de.kirchrath.andy.alert.data.entity.AlertSource;
import de.kirchrath.andy.alert.data.entity.OriginSource;
import de.kirchrath.andy.alert.data.entity.AlertStatus;
import de.kirchrath.andy.alert.data.entity.LifeArea;
import de.kirchrath.andy.alert.data.entity.ProjectProjection;
import de.kirchrath.andy.alert.data.entity.ProjectStatus;
import de.kirchrath.andy.alert.data.repository.CoreAlertProjectionRepository;
import de.kirchrath.andy.alert.data.repository.AlertRepository;
import de.kirchrath.andy.alert.data.repository.AlertTagRepository;
import de.kirchrath.andy.alert.data.repository.ProjectProjectionRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class CoreAlertEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String CORE_ALERT_TOPIC = "andy_core_alert";
    private static final String ALERT_TOPIC = "andy_alert_alert";
    private static final String DLT = "andy_alert_dlt";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private AlertRepository alertRepository;

    @Autowired
    private AlertTagRepository alertTagRepository;

    @Autowired
    private CoreAlertProjectionRepository projectionRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private KafkaTemplate<UUID, String> coreProducer;
    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        alertTagRepository.deleteAll();
        alertRepository.deleteAll();
        projectionRepository.deleteAll();
        projectProjectionRepository.deleteAll();
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        coreProducer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                KafkaTestUtils.producerProps(bootstrapServers), new UUIDSerializer(), new StringSerializer()));
        var consumerProps = KafkaTestUtils.consumerProps(bootstrapServers, "test-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        consumer = new DefaultKafkaConsumerFactory<>(consumerProps, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        consumer.subscribe(List.of(ALERT_TOPIC, DLT));
        await().atMost(TIMEOUT).until(() -> {
            consumer.poll(Duration.ofMillis(100));
            return !consumer.assignment().isEmpty();
        });
    }

    @AfterEach
    void tearDown() {
        consumer.close();
        coreProducer.destroy();
    }

    @Test
    void thatANewCoreAlertShouldResultIntoAnOpenAlertAndAPublishedAlertEvent() {
        // given
        var coreAlertId = UUID.randomUUID();

        // when
        sendCoreAlert(coreAlertId, 0, "NAS disk almost full", "CRITICAL");

        // then
        var event = awaitRecord(ALERT_TOPIC);
        var alert = alertRepository.findBySourceAndSourceId(AlertSource.CORE, coreAlertId).orElseThrow();
        assertThat(alert.title()).isEqualTo("NAS disk almost full");
        assertThat(alert.message()).isEqualTo("Volume 1 is 94 % full");
        assertThat(alert.affectedSystem()).isEqualTo("nas01");
        assertThat(alert.severity()).isEqualTo(AlertSeverity.CRITICAL);
        assertThat(alert.severityRank()).isZero();
        assertThat(alert.status()).isEqualTo(AlertStatus.OPEN);
        assertThat(alert.area()).isEqualTo(LifeArea.WORK);
        assertThat(projectionRepository.findByCoreAlertId(coreAlertId).orElseThrow().version()).isZero();
        assertThat(event.get("id").asString()).isEqualTo(alert.id().toString());
        assertThat(event.has("type")).isFalse();
        assertThat(event.get("data").get("title").asString()).isEqualTo("NAS disk almost full");
        assertThat(event.get("data").get("source").asString()).isEqualTo("CORE");
        assertThat(event.get("data").get("sourceId").asString()).isEqualTo(coreAlertId.toString());
        assertThat(event.get("data").get("area").asString()).isEqualTo("WORK");
        assertThat(event.get("audit").get("version").asLong()).isZero();
    }

    @Test
    void thatANewerVersionOfACoreAlertShouldResultIntoAnUpdatedAlert() {
        // given
        var coreAlertId = UUID.randomUUID();
        sendCoreAlert(coreAlertId, 0, "NAS disk almost full", "CRITICAL");
        awaitRecord(ALERT_TOPIC);

        // when
        sendCoreAlert(coreAlertId, 1, "NAS disk full", "INFO");

        // then
        var event = awaitRecord(ALERT_TOPIC);
        var alert = alertRepository.findBySourceAndSourceId(AlertSource.CORE, coreAlertId).orElseThrow();
        assertThat(alert.title()).isEqualTo("NAS disk full");
        assertThat(alert.severity()).isEqualTo(AlertSeverity.INFO);
        assertThat(alert.severityRank()).isEqualTo(2);
        assertThat(alert.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreAlertId(coreAlertId).orElseThrow().version()).isEqualTo(1L);
        assertThat(event.get("audit").get("version").asLong()).isEqualTo(1L);
    }

    @Test
    void thatAnOlderOrEqualVersionOfACoreAlertShouldResultIntoAnUnchangedAlert() {
        // given
        var coreAlertId = UUID.randomUUID();
        sendCoreAlert(coreAlertId, 2, "NAS disk almost full", "CRITICAL");
        awaitRecord(ALERT_TOPIC);

        // when
        sendCoreAlert(coreAlertId, 2, "Same version", "INFO");
        sendCoreAlert(coreAlertId, 1, "Older version", "INFO");
        sendCoreAlert(coreAlertId, 3, "Newer version", "INFO");

        // then
        var event = awaitRecord(ALERT_TOPIC);
        assertThat(event.get("data").get("title").asString()).isEqualTo("Newer version");
        var alert = alertRepository.findBySourceAndSourceId(AlertSource.CORE, coreAlertId).orElseThrow();
        assertThat(alert.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreAlertId(coreAlertId).orElseThrow().version()).isEqualTo(3L);
    }

    @Test
    void thatANewerVersionOfAnAcknowledgedAlertShouldResultIntoNewContentWithTheKeptStatus() {
        // given
        var coreAlertId = UUID.randomUUID();
        sendCoreAlert(coreAlertId, 0, "NAS disk almost full", "CRITICAL");
        awaitRecord(ALERT_TOPIC);
        var alert = alertRepository.findBySourceAndSourceId(AlertSource.CORE, coreAlertId).orElseThrow();
        alertRepository.save(alert.toBuilder().status(AlertStatus.ACKNOWLEDGED).build());

        // when
        sendCoreAlert(coreAlertId, 1, "NAS disk full", "INFO");

        // then
        var event = awaitRecord(ALERT_TOPIC);
        var updated = alertRepository.findById(alert.id()).orElseThrow();
        assertThat(updated.title()).isEqualTo("NAS disk full");
        assertThat(updated.status()).isEqualTo(AlertStatus.ACKNOWLEDGED);
        assertThat(event.get("data").get("status").asString()).isEqualTo("ACKNOWLEDGED");
    }

    @Test
    void thatACoreAlertWithAProjectShouldResultIntoAlertWithThatProjectUnlessItWasRejected() {
        // given
        var projectId = UUID.randomUUID();
        var rejectedId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, rejectedId, 1, LifeArea.WORK, ProjectStatus.REJECTED));
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 1, LifeArea.WORK, ProjectStatus.ACTIVE));
        var withProject = UUID.randomUUID();
        var withRejected = UUID.randomUUID();

        // when
        sendCoreAlert(withProject, 0, "NAS disk almost full", "CRITICAL", projectId);
        sendCoreAlert(withRejected, 0, "NAS disk almost full", "CRITICAL", rejectedId);

        // then
        await().atMost(TIMEOUT).until(
                () -> alertRepository.findBySourceAndSourceId(AlertSource.CORE, withRejected).isPresent());
        assertThat(alertRepository.findBySourceAndSourceId(AlertSource.CORE, withProject).orElseThrow().projectId())
                .isEqualTo(projectId);
        assertThat(alertRepository.findBySourceAndSourceId(AlertSource.CORE, withRejected).orElseThrow().projectId())
                .isNull();
    }

    @Test
    void thatANewerVersionOfACoreAlertShouldResultIntoTheKeptProject() {
        // given
        var projectId = UUID.randomUUID();
        var coreAlertId = UUID.randomUUID();
        sendCoreAlert(coreAlertId, 0, "NAS disk almost full", "CRITICAL", projectId);
        awaitRecords(ALERT_TOPIC);

        // when
        sendCoreAlert(coreAlertId, 1, "NAS disk almost full", "CRITICAL", UUID.randomUUID());

        // then
        await().atMost(TIMEOUT).until(
                () -> projectionRepository.findByCoreAlertId(coreAlertId).orElseThrow().version() == 1L);
        assertThat(alertRepository.findBySourceAndSourceId(AlertSource.CORE, coreAlertId).orElseThrow().projectId())
                .isEqualTo(projectId);
    }

    @Test
    void thatACoreAlertWithAnEmailOriginShouldResultIntoAlertWithSourceSenderAndSubject() {
        // given
        var coreAlertId = UUID.randomUUID();
        var origin = Map.<String, Object>of("source", "MAIL", "from", "Power company <billing@power.test>", "subject", "Invoice 4711");

        // when
        sendCoreAlert(coreAlertId, 0, "NAS disk almost full", "CRITICAL", null, origin);

        // then
        var event = awaitRecord(ALERT_TOPIC);
        var alert = alertRepository.findBySourceAndSourceId(AlertSource.CORE, coreAlertId).orElseThrow();
        assertThat(alert.originSource()).isEqualTo(OriginSource.MAIL);
        assertThat(alert.originFrom()).isEqualTo("Power company <billing@power.test>");
        assertThat(alert.originSubject()).isEqualTo("Invoice 4711");
        assertThat(event.get("data").get("origin").get("source").asString()).isEqualTo("MAIL");
        assertThat(event.get("data").get("origin").get("from").asString()).isEqualTo("Power company <billing@power.test>");
    }

    @Test
    void thatACoreAlertWithoutOriginShouldResultIntoAlertWithoutOrigin() {
        // given
        var coreAlertId = UUID.randomUUID();

        // when
        sendCoreAlert(coreAlertId, 0, "NAS disk almost full", "CRITICAL");

        // then
        awaitRecord(ALERT_TOPIC);
        var alert = alertRepository.findBySourceAndSourceId(AlertSource.CORE, coreAlertId).orElseThrow();
        assertThat(alert.originSource()).isNull();
    }

    @Test
    void thatAnUnreadableCoreAlertShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreAlertId = UUID.randomUUID();

        // when
        coreProducer.send(new ProducerRecord<>(CORE_ALERT_TOPIC, coreAlertId, "no json")).join();

        // then
        var record = awaitRecords(DLT).getFirst();
        assertThat(record).isEqualTo("no json");
        assertThat(projectionRepository.findByCoreAlertId(coreAlertId)).isEmpty();
    }

    @Test
    void thatAFailingCoreAlertShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreAlertId = UUID.randomUUID();

        // when
        sendCoreAlert(coreAlertId, 0, null, "CRITICAL");

        // then
        var event = jsonMapper.readTree(awaitRecords(DLT).getFirst());
        assertThat(event.get("id").asString()).isEqualTo(coreAlertId.toString());
        assertThat(alertRepository.findBySourceAndSourceId(AlertSource.CORE, coreAlertId)).isEmpty();
        assertThat(projectionRepository.findByCoreAlertId(coreAlertId)).isEmpty();
    }

    private void sendCoreAlert(UUID coreAlertId, long version, String title, String severity) {
        sendCoreAlert(coreAlertId, version, title, severity, null);
    }

    private void sendCoreAlert(UUID coreAlertId, long version, String title, String severity, UUID projectId) {
        sendCoreAlert(coreAlertId, version, title, severity, projectId, null);
    }

    private void sendCoreAlert(UUID coreAlertId, long version, String title, String severity, UUID projectId, Map<String, Object> origin) {
        sendCoreAlert(coreAlertId, version, title, severity, projectId, origin, null);
    }

    private void sendCoreAlert(UUID coreAlertId, long version, String title, String severity, UUID projectId, Map<String, Object> origin, List<String> tags) {
        var data = new java.util.LinkedHashMap<String, Object>();
        if (tags != null) {
            data.put("tags", tags);
        }
        data.put("title", title);
        data.put("message", "Volume 1 is 94 % full");
        data.put("severity", severity);
        data.put("affectedSystem", "nas01");
        var event = new java.util.LinkedHashMap<String, Object>(Map.of(
                "type", "ALERT",
                "id", coreAlertId,
                "area", "WORK",
                "audit", Map.of(
                        "createdDate", "2026-11-26T10:00:00+01:00",
                        "lastModifiedDate", "2026-11-26T10:00:00+01:00",
                        "version", version),
                "data", data));
        if (projectId != null) {
            event.put("projectId", projectId);
        }
        if (origin != null) {
            event.put("origin", origin);
        }
        coreProducer.send(CORE_ALERT_TOPIC, coreAlertId, jsonMapper.writeValueAsString(event)).join();
    }

    private JsonNode awaitRecord(String topic) {
        return jsonMapper.readTree(awaitRecords(topic).getFirst());
    }

    private List<String> awaitRecords(String topic) {
        return awaitRecords(topic, 1);
    }

    private List<String> awaitRecords(String topic, int count) {
        var values = new ArrayList<String>();
        await().atMost(TIMEOUT).until(() -> {
            KafkaTestUtils.getRecords(consumer, Duration.ofMillis(200)).records(topic)
                    .forEach(record -> values.add(record.value()));
            return values.size() >= count;
        });
        return values;
    }

    @Test
    void thatACoreAlertWithTagsShouldResultIntoAlertWithTheNormalizedTagsInItsEvent() {
        // given
        var coreAlertId = UUID.randomUUID();

        // when
        sendCoreAlert(coreAlertId, 0, "NAS disk almost full", "CRITICAL", null, null, List.of("Tax", " #home ", "tax"));

        // then
        var event = awaitRecord(ALERT_TOPIC);
        var alert = alertRepository.findBySourceAndSourceId(AlertSource.CORE, coreAlertId).orElseThrow();
        assertThat(alertTagRepository.findByAlertId(alert.id())).extracting(tag -> tag.tag())
                .containsExactlyInAnyOrder("tax", "home");
        assertThat(event.get("data").get("tags")).extracting(tag -> tag.asString()).containsExactly("home", "tax");
    }

    @Test
    void thatANewerVersionOfACoreAlertShouldReplaceTheTags() {
        // given
        var coreAlertId = UUID.randomUUID();
        sendCoreAlert(coreAlertId, 0, "NAS disk almost full", "CRITICAL", null, null, List.of("tax"));
        awaitRecord(ALERT_TOPIC);

        // when
        sendCoreAlert(coreAlertId, 1, "NAS disk almost full", "CRITICAL", null, null, List.of("home"));

        // then
        awaitRecord(ALERT_TOPIC);
        var alert = alertRepository.findBySourceAndSourceId(AlertSource.CORE, coreAlertId).orElseThrow();
        assertThat(alertTagRepository.findByAlertId(alert.id())).extracting(tag -> tag.tag())
                .containsExactly("home");
    }
}
