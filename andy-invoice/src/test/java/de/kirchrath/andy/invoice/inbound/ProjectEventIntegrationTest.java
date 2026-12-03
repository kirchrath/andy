package de.kirchrath.andy.invoice.inbound;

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

import de.kirchrath.andy.invoice.config.TestcontainersConfig;
import de.kirchrath.andy.invoice.data.entity.LifeArea;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.InvoiceSource;
import de.kirchrath.andy.invoice.data.entity.InvoiceStatus;

import de.kirchrath.andy.invoice.data.entity.ProjectStatus;
import de.kirchrath.andy.invoice.data.repository.InvoiceRepository;
import de.kirchrath.andy.invoice.data.repository.ProjectProjectionRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class ProjectEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String PROJECT_TOPIC = "andy_project_project";
    private static final String NOTE_TOPIC = "andy_invoice_invoice";
    private static final String DLT = "andy_invoice_dlt";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private KafkaTemplate<UUID, String> producer;
    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        invoiceRepository.deleteAll();
        projectProjectionRepository.deleteAll();
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                KafkaTestUtils.producerProps(bootstrapServers), new UUIDSerializer(), new StringSerializer()));
        var consumerProps = KafkaTestUtils.consumerProps(bootstrapServers, "test-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        consumer = new DefaultKafkaConsumerFactory<>(consumerProps, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        consumer.subscribe(List.of(NOTE_TOPIC, DLT));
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
    void thatANewProjectShouldResultIntoAProjectionAndANewerVersionIntoAnUpdate() {
        // given
        var projectId = UUID.randomUUID();

        // when
        sendProject(projectId, 0, "PROPOSED");
        await().atMost(TIMEOUT).until(() -> projectProjectionRepository.findByProjectId(projectId).isPresent());
        sendProject(projectId, 2, "ACTIVE");

        // then
        await().atMost(TIMEOUT).until(
                () -> projectProjectionRepository.findByProjectId(projectId).orElseThrow().version() == 2L);
        var projection = projectProjectionRepository.findByProjectId(projectId).orElseThrow();
        assertThat(projection.status()).isEqualTo(ProjectStatus.ACTIVE);
        assertThat(projection.area()).isEqualTo(LifeArea.WORK);
    }

    @Test
    void thatAnOlderOrEqualVersionOfAProjectShouldResultIntoAnUnchangedProjection() {
        // given
        var projectId = UUID.randomUUID();
        var other = UUID.randomUUID();
        sendProject(projectId, 3, "ACTIVE");
        await().atMost(TIMEOUT).until(() -> projectProjectionRepository.findByProjectId(projectId).isPresent());

        // when
        sendProject(projectId, 3, "ARCHIVED");
        sendProject(projectId, 2, "REJECTED");
        sendProject(other, 0, "ACTIVE");

        // then
        await().atMost(TIMEOUT).until(() -> projectProjectionRepository.findByProjectId(other).isPresent());
        assertThat(projectProjectionRepository.findByProjectId(projectId).orElseThrow().status())
                .isEqualTo(ProjectStatus.ACTIVE);
    }

    @Test
    void thatARejectedProjectShouldResultIntoInvoicesWithoutItAndPublishedInvoiceEvents() {
        // given
        var projectId = UUID.randomUUID();
        var inProject = save(projectId);
        var inOtherProject = save(UUID.randomUUID());
        sendProject(projectId, 0, "PROPOSED");
        await().atMost(TIMEOUT).until(() -> projectProjectionRepository.findByProjectId(projectId).isPresent());

        // when
        sendProject(projectId, 1, "REJECTED");

        // then
        var event = awaitRecord(NOTE_TOPIC);
        assertThat(event.get("id").asString()).isEqualTo(inProject.id().toString());
        assertThat(event.get("data").path("projectId").isMissingNode() || event.get("data").get("projectId").isNull()).isTrue();
        assertThat(invoiceRepository.findById(inProject.id())).get().extracting(Invoice::projectId).isNull();
        assertThat(invoiceRepository.findById(inProject.id())).get().extracting(Invoice::edited).isEqualTo(false);
        assertThat(invoiceRepository.findById(inOtherProject.id())).get().extracting(Invoice::projectId)
                .isEqualTo(inOtherProject.projectId());
    }

    @Test
    void thatAnArchivedProjectShouldResultIntoInvoicesThatKeepIt() {
        // given
        var projectId = UUID.randomUUID();
        var inProject = save(projectId);
        var marker = UUID.randomUUID();

        // when
        sendProject(projectId, 0, "ARCHIVED");
        sendProject(marker, 0, "ACTIVE");

        // then
        await().atMost(TIMEOUT).until(() -> projectProjectionRepository.findByProjectId(marker).isPresent());
        assertThat(invoiceRepository.findById(inProject.id())).get().extracting(Invoice::projectId).isEqualTo(projectId);
    }

    @Test
    void thatAnUnreadableProjectShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // when
        producer.send(new ProducerRecord<>(PROJECT_TOPIC, UUID.randomUUID(), "no json")).join();

        // then
        assertThat(awaitRecords(DLT).getFirst()).isEqualTo("no json");
    }

    private Invoice save(UUID projectId) {
        return invoiceRepository.save(Invoice.builder()
                .source(InvoiceSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(LifeArea.WORK)
                .projectId(projectId)
                .status(InvoiceStatus.OPEN)
                .issuer("Pay the gas bill")
                .amount(new java.math.BigDecimal("42.50"))
                .currency("EUR")
                .description("Before the end of the month")
                .paidDate(null)
                .edited(false)
                .build());
    }

    private void sendProject(UUID projectId, long version, String status) {
        var event = Map.of(
                "id", projectId,
                "audit", Map.of(
                        "createdDate", "2026-11-29T10:00:00+01:00",
                        "lastModifiedDate", "2026-11-29T10:00:00+01:00",
                        "version", version),
                "data", Map.of("name", "Website relaunch", "area", "WORK", "status", status));
        producer.send(PROJECT_TOPIC, projectId, jsonMapper.writeValueAsString(event)).join();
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
