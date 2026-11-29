package de.kirchrath.andy.alert.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
import de.kirchrath.andy.alert.data.entity.AlertStatus;
import de.kirchrath.andy.alert.data.entity.LifeArea;
import de.kirchrath.andy.alert.data.entity.OriginSource;
import de.kirchrath.andy.alert.data.repository.AlertRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class KafkaAlertEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String KAFKA_ALERT_TOPIC = "andy_kafka_alert";
    private static final String ALERT_TOPIC = "andy_alert_alert";
    private static final String DLT = "andy_alert_dlt";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private AlertRepository alertRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private KafkaTemplate<UUID, String> producer;
    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        alertRepository.deleteAll();
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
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
        producer.destroy();
    }

    @Test
    void thatAMessageOfADeadLetterTopicShouldResultIntoAnOpenAlertAndAPublishedAlertEvent() {
        // given
        var id = UUID.randomUUID();
        var data = data("partner", "orders_dlt");
        data.put("originalTopic", "orders");
        data.put("exceptionClass", "java.lang.IllegalStateException");
        data.put("exceptionMessage", "No stock");

        // when
        send(id, data);

        // then
        var event = awaitRecords(ALERT_TOPIC, 1).stream().map(jsonMapper::readTree).findFirst().orElseThrow();
        var alert = alertRepository.findBySourceAndSourceId(AlertSource.KAFKA, id).orElseThrow();
        assertThat(alert.title()).isEqualTo("orders_dlt");
        assertThat(alert.message()).isEqualTo("java.lang.IllegalStateException: No stock\nTopic: orders\n{\"order\":1}");
        assertThat(alert.severity()).isEqualTo(AlertSeverity.WARNING);
        assertThat(alert.severityRank()).isEqualTo(1);
        assertThat(alert.affectedSystem()).isEqualTo("partner");
        assertThat(alert.status()).isEqualTo(AlertStatus.OPEN);
        assertThat(alert.area()).isEqualTo(LifeArea.WORK);
        assertThat(alert.originSource()).isEqualTo(OriginSource.KAFKA);
        assertThat(alert.originFrom()).isEqualTo("partner");
        assertThat(alert.originSubject()).isEqualTo("orders_dlt");
        assertThat(event.get("id").asString()).isEqualTo(alert.id().toString());
        assertThat(event.get("data").get("source").asString()).isEqualTo("KAFKA");
        assertThat(event.get("data").get("area").asString()).isEqualTo("WORK");
        assertThat(event.get("data").get("origin").get("source").asString()).isEqualTo("KAFKA");
        assertThat(event.get("data").get("origin").get("from").asString()).isEqualTo("partner");
        assertThat(event.get("data").get("origin").get("subject").asString()).isEqualTo("orders_dlt");
    }

    @Test
    void thatMessagesWithLessInformationShouldResultIntoShorterAlertTexts() {
        // given
        var onlyClass = UUID.randomUUID();
        var cut = UUID.randomUUID();
        var classData = data("partner", "orders_dlt");
        classData.put("exceptionClass", "java.lang.IllegalStateException");
        var cutData = data("partner", "orders_dlt");
        cutData.put("exceptionMessage", "No stock");
        cutData.put("valueTruncated", true);

        // when
        send(onlyClass, classData);
        send(cut, cutData);

        // then
        awaitRecords(ALERT_TOPIC, 2);
        assertThat(alertRepository.findBySourceAndSourceId(AlertSource.KAFKA, onlyClass).orElseThrow().message())
                .isEqualTo("java.lang.IllegalStateException\n{\"order\":1}");
        assertThat(alertRepository.findBySourceAndSourceId(AlertSource.KAFKA, cut).orElseThrow().message())
                .isEqualTo("No stock\n{\"order\":1} …");
    }

    @Test
    void thatTheSameMessageTwiceShouldResultIntoOneAlertAndOneAlertEvent() {
        // given
        var id = UUID.randomUUID();
        var other = UUID.randomUUID();
        send(id, data("partner", "orders_dlt"));
        awaitRecords(ALERT_TOPIC, 1);

        // when
        send(id, data("partner", "orders_dlt"));
        send(other, data("partner", "orders_dlt"));

        // then
        awaitRecords(ALERT_TOPIC, 1);
        assertThat(alertRepository.findAll()).hasSize(2);
        assertThat(alertRepository.findBySourceAndSourceId(AlertSource.KAFKA, id)).isPresent();
    }

    @Test
    void thatAnUnreadableMessageShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // when
        producer.send(new ProducerRecord<>(KAFKA_ALERT_TOPIC, UUID.randomUUID(), "no json")).join();

        // then
        assertThat(awaitRecords(DLT, 1).getFirst()).isEqualTo("no json");
        assertThat(alertRepository.findAll()).isEmpty();
    }

    private Map<String, Object> data(String cluster, String topic) {
        var data = new LinkedHashMap<String, Object>();
        data.put("cluster", cluster);
        data.put("area", "WORK");
        data.put("topic", topic);
        data.put("partition", 0);
        data.put("offset", 17);
        data.put("timestamp", "2026-11-29T10:00:00+01:00");
        data.put("value", "{\"order\":1}");
        data.put("valueTruncated", false);
        return data;
    }

    private void send(UUID id, Map<String, Object> data) {
        producer.send(KAFKA_ALERT_TOPIC, id, jsonMapper.writeValueAsString(Map.of("id", id, "data", data))).join();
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
}
