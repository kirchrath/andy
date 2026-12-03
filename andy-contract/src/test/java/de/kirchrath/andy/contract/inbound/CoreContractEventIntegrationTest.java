package de.kirchrath.andy.contract.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.OffsetDateTime;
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

import de.kirchrath.andy.contract.config.TestcontainersConfig;
import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.LifeArea;
import de.kirchrath.andy.contract.data.entity.ContractSource;
import de.kirchrath.andy.contract.data.entity.OriginSource;
import de.kirchrath.andy.contract.data.entity.ContractStatus;
import de.kirchrath.andy.contract.data.entity.ProjectProjection;
import de.kirchrath.andy.contract.data.entity.ProjectStatus;
import de.kirchrath.andy.contract.data.repository.CoreContractProjectionRepository;
import de.kirchrath.andy.contract.data.repository.ContractRepository;
import de.kirchrath.andy.contract.data.repository.ContractTagRepository;
import de.kirchrath.andy.contract.data.repository.ProjectProjectionRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class CoreContractEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String CORE_TASK_TOPIC = "andy_core_contract";
    private static final String TASK_TOPIC = "andy_contract_contract";
    private static final String DLT = "andy_contract_dlt";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private ContractRepository contractRepository;

    @Autowired
    private ContractTagRepository contractTagRepository;

    @Autowired
    private CoreContractProjectionRepository projectionRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private KafkaTemplate<UUID, String> coreProducer;
    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        contractTagRepository.deleteAll();
        contractRepository.deleteAll();
        projectionRepository.deleteAll();
        projectProjectionRepository.deleteAll();
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        coreProducer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                KafkaTestUtils.producerProps(bootstrapServers), new UUIDSerializer(), new StringSerializer()));
        var consumerProps = KafkaTestUtils.consumerProps(bootstrapServers, "test-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        consumer = new DefaultKafkaConsumerFactory<>(consumerProps, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        consumer.subscribe(List.of(TASK_TOPIC, DLT));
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
    void thatANewCoreContractShouldResultIntoAnOpenContractAndAPublishedContractEvent() {
        // given
        var coreContractId = UUID.randomUUID();

        // when
        sendCoreContract(coreContractId, 0, "Pay the electricity bill", "Title EUR");

        // then
        var event = awaitRecord(TASK_TOPIC);
        var contract = contractRepository.findBySourceAndSourceId(ContractSource.CORE, coreContractId).orElseThrow();
        assertThat(contract.counterparty()).isEqualTo("Pay the electricity bill");
        assertThat(contract.description()).isEqualTo("Before the end of the month");
        assertThat(contract.cancellationDeadline()).isEqualTo(OffsetDateTime.parse("2026-11-30T12:00:00+01:00"));
        assertThat(contract.title()).isEqualTo("Title EUR");
        assertThat(contract.status()).isEqualTo(ContractStatus.ACTIVE);
        assertThat(contract.edited()).isFalse();
        assertThat(contract.area()).isEqualTo(LifeArea.WORK);
        assertThat(projectionRepository.findByCoreContractId(coreContractId).orElseThrow().version()).isZero();
        assertThat(event.get("id").asString()).isEqualTo(contract.id().toString());
        assertThat(event.has("type")).isFalse();
        assertThat(event.get("data").get("counterparty").asString()).isEqualTo("Pay the electricity bill");
        assertThat(event.get("data").get("source").asString()).isEqualTo("CORE");
        assertThat(event.get("data").get("sourceId").asString()).isEqualTo(coreContractId.toString());
        assertThat(event.get("data").get("area").asString()).isEqualTo("WORK");
        assertThat(event.get("audit").get("version").asLong()).isZero();
    }

    @Test
    void thatANewerVersionOfACoreContractShouldResultIntoAnUpdatedContract() {
        // given
        var coreContractId = UUID.randomUUID();
        sendCoreContract(coreContractId, 0, "Pay the electricity bill", "Title EUR");
        awaitRecord(TASK_TOPIC);

        // when
        sendCoreContract(coreContractId, 1, "Pay the gas bill", "Title USD");

        // then
        var event = awaitRecord(TASK_TOPIC);
        var contract = contractRepository.findBySourceAndSourceId(ContractSource.CORE, coreContractId).orElseThrow();
        assertThat(contract.counterparty()).isEqualTo("Pay the gas bill");
        assertThat(contract.title()).isEqualTo("Title USD");
        assertThat(contract.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreContractId(coreContractId).orElseThrow().version()).isEqualTo(1L);
        assertThat(event.get("audit").get("version").asLong()).isEqualTo(1L);
    }

    @Test
    void thatAnOlderOrEqualVersionOfACoreContractShouldResultIntoAnUnchangedContract() {
        // given
        var coreContractId = UUID.randomUUID();
        sendCoreContract(coreContractId, 2, "Pay the electricity bill", "Title EUR");
        awaitRecord(TASK_TOPIC);

        // when
        sendCoreContract(coreContractId, 2, "Same version", "Title USD");
        sendCoreContract(coreContractId, 1, "Older version", "Title USD");
        sendCoreContract(coreContractId, 3, "Newer version", "Title USD");

        // then
        var event = awaitRecord(TASK_TOPIC);
        assertThat(event.get("data").get("counterparty").asString()).isEqualTo("Newer version");
        var contract = contractRepository.findBySourceAndSourceId(ContractSource.CORE, coreContractId).orElseThrow();
        assertThat(contract.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreContractId(coreContractId).orElseThrow().version()).isEqualTo(3L);
    }

    @Test
    void thatACoreContractWithTagsShouldResultIntoAContractWithTheNormalizedTagsInItsEvent() {
        // given
        var coreContractId = UUID.randomUUID();

        // when
        sendCoreContract(coreContractId, 0, "Pay the electricity bill", "Title EUR", null, null, List.of("Tax", " #home ", "tax"));

        // then
        var event = awaitRecord(TASK_TOPIC);
        var contract = contractRepository.findBySourceAndSourceId(ContractSource.CORE, coreContractId).orElseThrow();
        assertThat(contractTagRepository.findByContractId(contract.id())).extracting(tag -> tag.tag())
                .containsExactlyInAnyOrder("tax", "home");
        assertThat(event.get("data").get("tags")).extracting(tag -> tag.asString()).containsExactly("home", "tax");
    }

    @Test
    void thatANewerVersionOfACoreContractShouldReplaceTheTagsUnlessTheContractWasEdited() {
        // given
        var replaced = UUID.randomUUID();
        var edited = UUID.randomUUID();
        sendCoreContract(replaced, 0, "Pay the electricity bill", "Title EUR", null, null, List.of("tax"));
        sendCoreContract(edited, 0, "Pay the gas bill", "Title EUR", null, null, List.of("tax"));
        awaitRecords(TASK_TOPIC, 2);
        var editedContract = contractRepository.findBySourceAndSourceId(ContractSource.CORE, edited).orElseThrow();
        contractRepository.save(editedContract.toBuilder().edited(true).build());

        // when
        sendCoreContract(replaced, 1, "Pay the electricity bill", "Title EUR", null, null, List.of("home"));
        sendCoreContract(edited, 1, "Pay the gas bill", "Title EUR", null, null, List.of("home"));

        // then
        awaitRecord(TASK_TOPIC);
        var replacedContract = contractRepository.findBySourceAndSourceId(ContractSource.CORE, replaced).orElseThrow();
        assertThat(contractTagRepository.findByContractId(replacedContract.id())).extracting(tag -> tag.tag())
                .containsExactly("home");
        assertThat(contractTagRepository.findByContractId(editedContract.id())).extracting(tag -> tag.tag())
                .containsExactly("tax");
    }

    @Test
    void thatANewerVersionOfAnEditedContractShouldResultIntoTheKeptUserChanges() {
        // given
        var coreContractId = UUID.randomUUID();
        sendCoreContract(coreContractId, 0, "Pay the electricity bill", "Title EUR");
        awaitRecord(TASK_TOPIC);
        var contract = contractRepository.findBySourceAndSourceId(ContractSource.CORE, coreContractId).orElseThrow();
        contractRepository.save(contract.toBuilder().counterparty("Edited by the user").edited(true).build());

        // when
        sendCoreContract(coreContractId, 1, "Pay the gas bill", "Title USD");

        // then
        await().atMost(TIMEOUT).until(
                () -> projectionRepository.findByCoreContractId(coreContractId).orElseThrow().version() == 1L);
        assertThat(contractRepository.findById(contract.id())).get().extracting(Contract::counterparty).isEqualTo("Edited by the user");
        assertThat(KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(1)).count()).isZero();
    }

    @Test
    void thatACoreContractWithAProjectShouldResultIntoContractWithThatProjectUnlessItWasRejected() {
        // given
        var projectId = UUID.randomUUID();
        var rejectedId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, rejectedId, 1, LifeArea.WORK, ProjectStatus.REJECTED));
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 1, LifeArea.WORK, ProjectStatus.ACTIVE));
        var withProject = UUID.randomUUID();
        var withRejected = UUID.randomUUID();

        // when
        sendCoreContract(withProject, 0, "Pay the electricity bill", "EUR", projectId);
        sendCoreContract(withRejected, 0, "Pay the electricity bill", "EUR", rejectedId);

        // then
        await().atMost(TIMEOUT).until(
                () -> contractRepository.findBySourceAndSourceId(ContractSource.CORE, withRejected).isPresent());
        assertThat(contractRepository.findBySourceAndSourceId(ContractSource.CORE, withProject).orElseThrow().projectId())
                .isEqualTo(projectId);
        assertThat(contractRepository.findBySourceAndSourceId(ContractSource.CORE, withRejected).orElseThrow().projectId())
                .isNull();
    }

    @Test
    void thatANewerVersionOfACoreContractShouldResultIntoTheProjectOfThatVersionUnlessTheContractWasEdited() {
        // given
        var projectId = UUID.randomUUID();
        var coreContractId = UUID.randomUUID();
        var editedId = UUID.randomUUID();
        sendCoreContract(coreContractId, 0, "Pay the electricity bill", "Title EUR");
        sendCoreContract(editedId, 0, "Pay the electricity bill", "Title EUR");
        awaitRecords(TASK_TOPIC, 2);
        var edited = contractRepository.findBySourceAndSourceId(ContractSource.CORE, editedId).orElseThrow();
        contractRepository.save(edited.toBuilder().edited(true).build());

        // when
        sendCoreContract(coreContractId, 1, "Pay the electricity bill", "EUR", projectId);
        sendCoreContract(editedId, 1, "Pay the electricity bill", "EUR", projectId);

        // then
        await().atMost(TIMEOUT).until(
                () -> projectionRepository.findByCoreContractId(editedId).orElseThrow().version() == 1L);
        assertThat(contractRepository.findBySourceAndSourceId(ContractSource.CORE, coreContractId).orElseThrow().projectId())
                .isEqualTo(projectId);
        assertThat(contractRepository.findBySourceAndSourceId(ContractSource.CORE, editedId).orElseThrow().projectId())
                .isNull();
    }

    @Test
    void thatACoreContractWithAnEmailOriginShouldResultIntoContractWithSourceSenderAndSubject() {
        // given
        var coreContractId = UUID.randomUUID();
        var origin = Map.<String, Object>of("source", "MAIL", "from", "Power company <billing@power.test>", "subject", "Contract 4711");

        // when
        sendCoreContract(coreContractId, 0, "Pay the electricity bill", "Title EUR", null, origin);

        // then
        var event = awaitRecord(TASK_TOPIC);
        var contract = contractRepository.findBySourceAndSourceId(ContractSource.CORE, coreContractId).orElseThrow();
        assertThat(contract.originSource()).isEqualTo(OriginSource.MAIL);
        assertThat(contract.originFrom()).isEqualTo("Power company <billing@power.test>");
        assertThat(contract.originSubject()).isEqualTo("Contract 4711");
        assertThat(event.get("data").get("origin").get("source").asString()).isEqualTo("MAIL");
        assertThat(event.get("data").get("origin").get("from").asString()).isEqualTo("Power company <billing@power.test>");
    }

    @Test
    void thatACoreContractWithoutOriginShouldResultIntoContractWithoutOrigin() {
        // given
        var coreContractId = UUID.randomUUID();

        // when
        sendCoreContract(coreContractId, 0, "Pay the electricity bill", "Title EUR");

        // then
        awaitRecord(TASK_TOPIC);
        var contract = contractRepository.findBySourceAndSourceId(ContractSource.CORE, coreContractId).orElseThrow();
        assertThat(contract.originSource()).isNull();
    }

    @Test
    void thatAnUnreadableCoreContractShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreContractId = UUID.randomUUID();

        // when
        coreProducer.send(new ProducerRecord<>(CORE_TASK_TOPIC, coreContractId, "no json")).join();

        // then
        var record = awaitRecords(DLT).getFirst();
        assertThat(record).isEqualTo("no json");
        assertThat(projectionRepository.findByCoreContractId(coreContractId)).isEmpty();
    }

    @Test
    void thatAFailingCoreContractShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreContractId = UUID.randomUUID();

        // when
        sendCoreContract(coreContractId, 0, null, "Title EUR");

        // then
        var event = jsonMapper.readTree(awaitRecords(DLT).getFirst());
        assertThat(event.get("id").asString()).isEqualTo(coreContractId.toString());
        assertThat(contractRepository.findBySourceAndSourceId(ContractSource.CORE, coreContractId)).isEmpty();
        assertThat(projectionRepository.findByCoreContractId(coreContractId)).isEmpty();
    }

    private void sendCoreContract(UUID coreContractId, long version, String counterparty, String title) {
        sendCoreContract(coreContractId, version, counterparty, title, null);
    }

    private void sendCoreContract(UUID coreContractId, long version, String counterparty, String title, UUID projectId) {
        sendCoreContract(coreContractId, version, counterparty, title, projectId, null);
    }

    private void sendCoreContract(UUID coreContractId, long version, String counterparty, String title, UUID projectId, Map<String, Object> origin) {
        sendCoreContract(coreContractId, version, counterparty, title, projectId, origin, null);
    }

    private void sendCoreContract(UUID coreContractId, long version, String counterparty, String title, UUID projectId, Map<String, Object> origin, List<String> tags) {
        var data = new java.util.LinkedHashMap<String, Object>();
        if (tags != null) {
            data.put("tags", tags);
        }
        data.put("counterparty", counterparty);
        data.put("description", "Before the end of the month");
        data.put("cancellationDeadline", "2026-11-30T12:00:00+01:00");
        data.put("title", title);
        var event = new java.util.LinkedHashMap<String, Object>(Map.of(
                "type", "TASK",
                "id", coreContractId,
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
        coreProducer.send(CORE_TASK_TOPIC, coreContractId, jsonMapper.writeValueAsString(event)).join();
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
}
