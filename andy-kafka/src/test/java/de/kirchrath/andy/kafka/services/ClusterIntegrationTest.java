package de.kirchrath.andy.kafka.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.testcontainers.kafka.KafkaContainer;

import de.kirchrath.andy.kafka.config.ForeignClusterConfig;
import de.kirchrath.andy.kafka.config.TestcontainersConfig;
import de.kirchrath.andy.kafka.data.entity.ClusterStatus;
import de.kirchrath.andy.kafka.data.repository.ClusterRepository;
import de.kirchrath.andy.kafka.outbound.ClusterClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = "app.sources.poll-interval=1h")
@Import({TestcontainersConfig.class, ForeignClusterConfig.class})
class ClusterIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String ALERT_TOPIC = "andy_kafka_alert";

    @Autowired
    private ClusterApplicationService clusterApplicationService;

    @Autowired
    private ClusterRepository clusterRepository;

    @Autowired
    private ClusterClient clusterClient;

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    @Qualifier("foreignKafkaContainer")
    private KafkaContainer foreignKafka;

    @Autowired
    private JsonMapper jsonMapper;

    private Consumer<String, String> consumer;
    private String topic;

    @BeforeEach
    void setUp() throws ExecutionException, InterruptedException {
        clusterRepository.deleteAll();
        clusterClient.close("partner");
        clusterClient.close("broken");
        topic = "orders_" + UUID.randomUUID().toString().substring(0, 8) + "_dlt";
        try (var admin = AdminClient.create(Map.<String, Object>of("bootstrap.servers", foreignKafka.getBootstrapServers()))) {
            admin.createTopics(List.of(new NewTopic(topic, 1, (short) 1))).all().get();
        }
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        var consumerProps = KafkaTestUtils.consumerProps(bootstrapServers, "test-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        consumer = new DefaultKafkaConsumerFactory<>(consumerProps, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        consumer.subscribe(List.of(ALERT_TOPIC));
        await().atMost(TIMEOUT).until(() -> {
            consumer.poll(Duration.ofMillis(100));
            return !consumer.assignment().isEmpty();
        });
        // The first poll only finds the topic and its end; messages that are written afterwards are new.
        clusterApplicationService.poll("partner");
    }

    @AfterEach
    void tearDown() {
        consumer.close();
        clusterClient.close("partner");
    }

    @Test
    void thatAMessageOfADeadLetterTopicShouldResultIntoAnAlertEvent() {
        // given
        send(topic, "42", "{\"order\":1}", Map.of(
                "kafka_dlt-original-topic", "orders",
                "kafka_dlt-exception-fqcn", "java.lang.IllegalStateException",
                "kafka_dlt-exception-message", "No stock"));

        // when
        var event = awaitEvents(1, "partner").getFirst();

        // then
        var data = event.get("data");
        assertThat(data.get("cluster").asString()).isEqualTo("partner");
        assertThat(data.get("area").asString()).isEqualTo("WORK");
        assertThat(data.get("topic").asString()).isEqualTo(topic);
        assertThat(data.get("originalTopic").asString()).isEqualTo("orders");
        assertThat(data.get("key").asString()).isEqualTo("42");
        assertThat(data.get("value").asString()).isEqualTo("{\"order\":1}");
        assertThat(data.get("exceptionMessage").asString()).isEqualTo("No stock");
        var cluster = clusterRepository.findByName("partner").orElseThrow();
        assertThat(cluster.status()).isEqualTo(ClusterStatus.OK);
        assertThat(cluster.lastPolledDate()).isNotNull();
    }

    @Test
    void thatAnotherTopicShouldResultIntoNoAlertAndTheSameMessageNeverTwice() {
        // given
        send("orders_" + UUID.randomUUID().toString().substring(0, 8), null, "not a dead letter", Map.of());
        send(topic, null, "dead letter", Map.of());
        awaitEvents(1, "partner");

        // when
        clusterApplicationService.poll("partner");
        clusterClient.close("partner");
        clusterApplicationService.poll("partner");

        // then
        assertThat(pollEvents()).isEmpty();
    }

    @Test
    void thatADisabledClusterShouldResultIntoNoAlertUntilItIsEnabledAgain() {
        // given
        var disabled = clusterApplicationService.changeEnabled("partner", false);
        send(topic, null, "while disabled", Map.of());

        // when
        clusterApplicationService.poll("partner");

        // then
        assertThat(disabled.enabled()).isFalse();
        assertThat(pollEvents()).isEmpty();

        // when
        clusterApplicationService.changeEnabled("partner", true);

        // then
        var event = awaitEvents(1, "partner").getFirst();
        assertThat(event.get("data").get("value").asString()).isEqualTo("while disabled");
    }

    @Test
    void thatAFailingClusterShouldResultIntoAFailedClusterWithItsError() {
        // when
        clusterApplicationService.poll("broken");
        clusterApplicationService.poll("broken");

        // then
        var cluster = clusterRepository.findByName("broken").orElseThrow();
        assertThat(cluster.status()).isEqualTo(ClusterStatus.FAILED);
        assertThat(cluster.failures()).isEqualTo(2);
        assertThat(cluster.lastError()).isNotBlank();
    }

    @Test
    void thatListingTheClustersShouldResultIntoAllConfiguredClustersByName() {
        // when
        var names = clusterApplicationService.findClusterNames();

        // then
        assertThat(names).containsExactly("broken", "partner");
    }

    private void send(String topicName, String key, String value, Map<String, String> headers) {
        var properties = Map.<String, Object>of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, foreignKafka.getBootstrapServers(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        try (var producer = new KafkaProducer<String, String>(properties)) {
            var record = new ProducerRecord<>(topicName, key, value);
            headers.forEach((name, header) -> record.headers().add(name, header.getBytes()));
            producer.send(record).get();
        } catch (InterruptedException | ExecutionException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private List<JsonNode> pollEvents() {
        var values = new ArrayList<JsonNode>();
        KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(2)).records(ALERT_TOPIC)
                .forEach(record -> values.add(jsonMapper.readTree(record.value())));
        return values;
    }

    /** Polls the cluster until the given number of alert events arrived. */
    private List<JsonNode> awaitEvents(int count, String cluster) {
        var events = new ArrayList<JsonNode>();
        await().atMost(TIMEOUT).until(() -> {
            clusterApplicationService.poll(cluster);
            events.addAll(pollEvents());
            return events.size() >= count;
        });
        return events;
    }
}
