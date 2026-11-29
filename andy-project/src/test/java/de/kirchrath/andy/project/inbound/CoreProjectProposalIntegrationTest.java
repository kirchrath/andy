package de.kirchrath.andy.project.inbound;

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

import de.kirchrath.andy.project.config.TestcontainersConfig;
import de.kirchrath.andy.project.data.entity.LifeArea;
import de.kirchrath.andy.project.data.entity.Project;
import de.kirchrath.andy.project.data.entity.ProjectStatus;
import de.kirchrath.andy.project.data.repository.ProjectRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class CoreProjectProposalIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String CORE_PROJECT_TOPIC = "andy_core_project";
    private static final String PROJECT_TOPIC = "andy_project_project";
    private static final String DLT = "andy_project_dlt";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private KafkaTemplate<UUID, String> coreProducer;
    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        projectRepository.deleteAll();
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        coreProducer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                KafkaTestUtils.producerProps(bootstrapServers), new UUIDSerializer(), new StringSerializer()));
        var consumerProps = KafkaTestUtils.consumerProps(bootstrapServers, "test-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        consumer = new DefaultKafkaConsumerFactory<>(consumerProps, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        consumer.subscribe(List.of(PROJECT_TOPIC, DLT));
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
    void thatANewProposalShouldResultIntoAProposedProjectWithTheIdOfTheProposalAndAPublishedEvent() {
        // given
        var id = UUID.randomUUID();

        // when
        sendProposal(id, " Website relaunch ", "New website");

        // then
        var event = awaitRecord(PROJECT_TOPIC);
        var project = projectRepository.findById(id).orElseThrow();
        assertThat(project.name()).isEqualTo("Website relaunch");
        assertThat(project.description()).isEqualTo("New website");
        assertThat(project.status()).isEqualTo(ProjectStatus.PROPOSED);
        assertThat(project.area()).isEqualTo(LifeArea.WORK);
        assertThat(event.get("id").asString()).isEqualTo(id.toString());
        assertThat(event.get("data").get("status").asString()).isEqualTo("PROPOSED");
        assertThat(event.get("audit").get("version").asLong()).isZero();
    }

    @Test
    void thatAProposalThatArrivesAgainShouldResultIntoNoChange() {
        // given
        var id = UUID.randomUUID();
        var other = UUID.randomUUID();
        sendProposal(id, "Move", null);
        awaitRecord(PROJECT_TOPIC);

        // when
        sendProposal(id, "Move", "Changed");
        sendProposal(other, "Taxes", null);

        // then
        var event = awaitRecord(PROJECT_TOPIC);
        assertThat(event.get("id").asString()).isEqualTo(other.toString());
        assertThat(projectRepository.findById(id)).get().extracting(Project::description).isNull();
    }

    @Test
    void thatAProposalWithTheNameOfAnExistingProjectShouldResultIntoARejectedProject() {
        // given
        projectRepository.save(Project.builder()
                .name("Move").nameKey("move").status(ProjectStatus.ARCHIVED).area(LifeArea.WORK).build());
        var id = UUID.randomUUID();

        // when
        sendProposal(id, "MOVE", null);

        // then
        var event = awaitRecord(PROJECT_TOPIC);
        assertThat(event.get("data").get("status").asString()).isEqualTo("REJECTED");
        assertThat(projectRepository.findById(id).orElseThrow().status()).isEqualTo(ProjectStatus.REJECTED);
    }

    @Test
    void thatAnUnreadableProposalShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var id = UUID.randomUUID();

        // when
        coreProducer.send(new ProducerRecord<>(CORE_PROJECT_TOPIC, id, "no json")).join();

        // then
        assertThat(awaitRecords(DLT).getFirst()).isEqualTo("no json");
        assertThat(projectRepository.findById(id)).isEmpty();
    }

    @Test
    void thatAFailingProposalShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var id = UUID.randomUUID();

        // when
        sendProposal(id, null, null);

        // then
        var event = jsonMapper.readTree(awaitRecords(DLT).getFirst());
        assertThat(event.get("id").asString()).isEqualTo(id.toString());
        assertThat(projectRepository.findById(id)).isEmpty();
    }

    private void sendProposal(UUID id, String name, String description) {
        var data = new java.util.LinkedHashMap<String, Object>();
        data.put("name", name);
        data.put("description", description);
        data.put("area", "WORK");
        var event = Map.of(
                "id", id,
                "audit", Map.of(
                        "createdDate", "2026-11-29T10:00:00+01:00",
                        "lastModifiedDate", "2026-11-29T10:00:00+01:00",
                        "version", 0),
                "data", data);
        coreProducer.send(CORE_PROJECT_TOPIC, id, jsonMapper.writeValueAsString(event)).join();
    }

    private JsonNode awaitRecord(String topic) {
        return jsonMapper.readTree(awaitRecords(topic).getFirst());
    }

    private List<String> awaitRecords(String topic) {
        var values = new ArrayList<String>();
        await().atMost(TIMEOUT).until(() -> {
            KafkaTestUtils.getRecords(consumer, Duration.ofMillis(200)).records(topic)
                    .forEach(record -> values.add(record.value()));
            return !values.isEmpty();
        });
        return values;
    }
}
