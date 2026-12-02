package de.kirchrath.andy.invoice.inbound;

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

import de.kirchrath.andy.invoice.config.TestcontainersConfig;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.LifeArea;
import de.kirchrath.andy.invoice.data.entity.InvoiceSource;
import de.kirchrath.andy.invoice.data.entity.OriginSource;
import de.kirchrath.andy.invoice.data.entity.InvoiceStatus;
import de.kirchrath.andy.invoice.data.entity.ProjectProjection;
import de.kirchrath.andy.invoice.data.entity.ProjectStatus;
import de.kirchrath.andy.invoice.data.repository.CoreInvoiceProjectionRepository;
import de.kirchrath.andy.invoice.data.repository.InvoiceRepository;
import de.kirchrath.andy.invoice.data.repository.InvoiceTagRepository;
import de.kirchrath.andy.invoice.data.repository.ProjectProjectionRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class CoreInvoiceEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String CORE_TASK_TOPIC = "andy_core_invoice";
    private static final String TASK_TOPIC = "andy_invoice_invoice";
    private static final String DLT = "andy_invoice_dlt";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private InvoiceTagRepository invoiceTagRepository;

    @Autowired
    private CoreInvoiceProjectionRepository projectionRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private KafkaTemplate<UUID, String> coreProducer;
    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        invoiceTagRepository.deleteAll();
        invoiceRepository.deleteAll();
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
    void thatANewCoreInvoiceShouldResultIntoAnOpenInvoiceAndAPublishedInvoiceEvent() {
        // given
        var coreInvoiceId = UUID.randomUUID();

        // when
        sendCoreInvoice(coreInvoiceId, 0, "Pay the electricity bill", "EUR");

        // then
        var event = awaitRecord(TASK_TOPIC);
        var invoice = invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, coreInvoiceId).orElseThrow();
        assertThat(invoice.issuer()).isEqualTo("Pay the electricity bill");
        assertThat(invoice.description()).isEqualTo("Before the end of the month");
        assertThat(invoice.dueDate()).isEqualTo(OffsetDateTime.parse("2026-11-30T12:00:00+01:00"));
        assertThat(invoice.currency()).isEqualTo("EUR");
        assertThat(invoice.status()).isEqualTo(InvoiceStatus.OPEN);
        assertThat(invoice.edited()).isFalse();
        assertThat(invoice.area()).isEqualTo(LifeArea.WORK);
        assertThat(projectionRepository.findByCoreInvoiceId(coreInvoiceId).orElseThrow().version()).isZero();
        assertThat(event.get("id").asString()).isEqualTo(invoice.id().toString());
        assertThat(event.has("type")).isFalse();
        assertThat(event.get("data").get("issuer").asString()).isEqualTo("Pay the electricity bill");
        assertThat(event.get("data").get("source").asString()).isEqualTo("CORE");
        assertThat(event.get("data").get("sourceId").asString()).isEqualTo(coreInvoiceId.toString());
        assertThat(event.get("data").get("area").asString()).isEqualTo("WORK");
        assertThat(event.get("audit").get("version").asLong()).isZero();
    }

    @Test
    void thatANewerVersionOfACoreInvoiceShouldResultIntoAnUpdatedInvoice() {
        // given
        var coreInvoiceId = UUID.randomUUID();
        sendCoreInvoice(coreInvoiceId, 0, "Pay the electricity bill", "EUR");
        awaitRecord(TASK_TOPIC);

        // when
        sendCoreInvoice(coreInvoiceId, 1, "Pay the gas bill", "USD");

        // then
        var event = awaitRecord(TASK_TOPIC);
        var invoice = invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, coreInvoiceId).orElseThrow();
        assertThat(invoice.issuer()).isEqualTo("Pay the gas bill");
        assertThat(invoice.currency()).isEqualTo("USD");
        assertThat(invoice.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreInvoiceId(coreInvoiceId).orElseThrow().version()).isEqualTo(1L);
        assertThat(event.get("audit").get("version").asLong()).isEqualTo(1L);
    }

    @Test
    void thatAnOlderOrEqualVersionOfACoreInvoiceShouldResultIntoAnUnchangedInvoice() {
        // given
        var coreInvoiceId = UUID.randomUUID();
        sendCoreInvoice(coreInvoiceId, 2, "Pay the electricity bill", "EUR");
        awaitRecord(TASK_TOPIC);

        // when
        sendCoreInvoice(coreInvoiceId, 2, "Same version", "USD");
        sendCoreInvoice(coreInvoiceId, 1, "Older version", "USD");
        sendCoreInvoice(coreInvoiceId, 3, "Newer version", "USD");

        // then
        var event = awaitRecord(TASK_TOPIC);
        assertThat(event.get("data").get("issuer").asString()).isEqualTo("Newer version");
        var invoice = invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, coreInvoiceId).orElseThrow();
        assertThat(invoice.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreInvoiceId(coreInvoiceId).orElseThrow().version()).isEqualTo(3L);
    }

    @Test
    void thatACoreInvoiceWithTagsShouldResultIntoAInvoiceWithTheNormalizedTagsInItsEvent() {
        // given
        var coreInvoiceId = UUID.randomUUID();

        // when
        sendCoreInvoice(coreInvoiceId, 0, "Pay the electricity bill", "EUR", null, null, List.of("Tax", " #home ", "tax"));

        // then
        var event = awaitRecord(TASK_TOPIC);
        var invoice = invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, coreInvoiceId).orElseThrow();
        assertThat(invoiceTagRepository.findByInvoiceId(invoice.id())).extracting(tag -> tag.tag())
                .containsExactlyInAnyOrder("tax", "home");
        assertThat(event.get("data").get("tags")).extracting(tag -> tag.asString()).containsExactly("home", "tax");
    }

    @Test
    void thatANewerVersionOfACoreInvoiceShouldReplaceTheTagsUnlessTheInvoiceWasEdited() {
        // given
        var replaced = UUID.randomUUID();
        var edited = UUID.randomUUID();
        sendCoreInvoice(replaced, 0, "Pay the electricity bill", "EUR", null, null, List.of("tax"));
        sendCoreInvoice(edited, 0, "Pay the gas bill", "EUR", null, null, List.of("tax"));
        awaitRecords(TASK_TOPIC, 2);
        var editedInvoice = invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, edited).orElseThrow();
        invoiceRepository.save(editedInvoice.toBuilder().edited(true).build());

        // when
        sendCoreInvoice(replaced, 1, "Pay the electricity bill", "EUR", null, null, List.of("home"));
        sendCoreInvoice(edited, 1, "Pay the gas bill", "EUR", null, null, List.of("home"));

        // then
        awaitRecord(TASK_TOPIC);
        var replacedInvoice = invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, replaced).orElseThrow();
        assertThat(invoiceTagRepository.findByInvoiceId(replacedInvoice.id())).extracting(tag -> tag.tag())
                .containsExactly("home");
        assertThat(invoiceTagRepository.findByInvoiceId(editedInvoice.id())).extracting(tag -> tag.tag())
                .containsExactly("tax");
    }

    @Test
    void thatANewerVersionOfAnEditedInvoiceShouldResultIntoTheKeptUserChanges() {
        // given
        var coreInvoiceId = UUID.randomUUID();
        sendCoreInvoice(coreInvoiceId, 0, "Pay the electricity bill", "EUR");
        awaitRecord(TASK_TOPIC);
        var invoice = invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, coreInvoiceId).orElseThrow();
        invoiceRepository.save(invoice.toBuilder().issuer("Edited by the user").edited(true).build());

        // when
        sendCoreInvoice(coreInvoiceId, 1, "Pay the gas bill", "USD");

        // then
        await().atMost(TIMEOUT).until(
                () -> projectionRepository.findByCoreInvoiceId(coreInvoiceId).orElseThrow().version() == 1L);
        assertThat(invoiceRepository.findById(invoice.id())).get().extracting(Invoice::issuer).isEqualTo("Edited by the user");
        assertThat(KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(1)).count()).isZero();
    }

    @Test
    void thatACoreInvoiceWithAProjectShouldResultIntoInvoiceWithThatProjectUnlessItWasRejected() {
        // given
        var projectId = UUID.randomUUID();
        var rejectedId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, rejectedId, 1, LifeArea.WORK, ProjectStatus.REJECTED));
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 1, LifeArea.WORK, ProjectStatus.ACTIVE));
        var withProject = UUID.randomUUID();
        var withRejected = UUID.randomUUID();

        // when
        sendCoreInvoice(withProject, 0, "Pay the electricity bill", "EUR", projectId);
        sendCoreInvoice(withRejected, 0, "Pay the electricity bill", "EUR", rejectedId);

        // then
        await().atMost(TIMEOUT).until(
                () -> invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, withRejected).isPresent());
        assertThat(invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, withProject).orElseThrow().projectId())
                .isEqualTo(projectId);
        assertThat(invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, withRejected).orElseThrow().projectId())
                .isNull();
    }

    @Test
    void thatANewerVersionOfACoreInvoiceShouldResultIntoTheProjectOfThatVersionUnlessTheInvoiceWasEdited() {
        // given
        var projectId = UUID.randomUUID();
        var coreInvoiceId = UUID.randomUUID();
        var editedId = UUID.randomUUID();
        sendCoreInvoice(coreInvoiceId, 0, "Pay the electricity bill", "EUR");
        sendCoreInvoice(editedId, 0, "Pay the electricity bill", "EUR");
        awaitRecords(TASK_TOPIC, 2);
        var edited = invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, editedId).orElseThrow();
        invoiceRepository.save(edited.toBuilder().edited(true).build());

        // when
        sendCoreInvoice(coreInvoiceId, 1, "Pay the electricity bill", "EUR", projectId);
        sendCoreInvoice(editedId, 1, "Pay the electricity bill", "EUR", projectId);

        // then
        await().atMost(TIMEOUT).until(
                () -> projectionRepository.findByCoreInvoiceId(editedId).orElseThrow().version() == 1L);
        assertThat(invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, coreInvoiceId).orElseThrow().projectId())
                .isEqualTo(projectId);
        assertThat(invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, editedId).orElseThrow().projectId())
                .isNull();
    }

    @Test
    void thatACoreInvoiceWithAnEmailOriginShouldResultIntoInvoiceWithSourceSenderAndSubject() {
        // given
        var coreInvoiceId = UUID.randomUUID();
        var origin = Map.<String, Object>of("source", "MAIL", "from", "Power company <billing@power.test>", "subject", "Invoice 4711");

        // when
        sendCoreInvoice(coreInvoiceId, 0, "Pay the electricity bill", "EUR", null, origin);

        // then
        var event = awaitRecord(TASK_TOPIC);
        var invoice = invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, coreInvoiceId).orElseThrow();
        assertThat(invoice.originSource()).isEqualTo(OriginSource.MAIL);
        assertThat(invoice.originFrom()).isEqualTo("Power company <billing@power.test>");
        assertThat(invoice.originSubject()).isEqualTo("Invoice 4711");
        assertThat(event.get("data").get("origin").get("source").asString()).isEqualTo("MAIL");
        assertThat(event.get("data").get("origin").get("from").asString()).isEqualTo("Power company <billing@power.test>");
    }

    @Test
    void thatACoreInvoiceWithoutOriginShouldResultIntoInvoiceWithoutOrigin() {
        // given
        var coreInvoiceId = UUID.randomUUID();

        // when
        sendCoreInvoice(coreInvoiceId, 0, "Pay the electricity bill", "EUR");

        // then
        awaitRecord(TASK_TOPIC);
        var invoice = invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, coreInvoiceId).orElseThrow();
        assertThat(invoice.originSource()).isNull();
    }

    @Test
    void thatAnUnreadableCoreInvoiceShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreInvoiceId = UUID.randomUUID();

        // when
        coreProducer.send(new ProducerRecord<>(CORE_TASK_TOPIC, coreInvoiceId, "no json")).join();

        // then
        var record = awaitRecords(DLT).getFirst();
        assertThat(record).isEqualTo("no json");
        assertThat(projectionRepository.findByCoreInvoiceId(coreInvoiceId)).isEmpty();
    }

    @Test
    void thatAFailingCoreInvoiceShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreInvoiceId = UUID.randomUUID();

        // when
        sendCoreInvoice(coreInvoiceId, 0, null, "EUR");

        // then
        var event = jsonMapper.readTree(awaitRecords(DLT).getFirst());
        assertThat(event.get("id").asString()).isEqualTo(coreInvoiceId.toString());
        assertThat(invoiceRepository.findBySourceAndSourceId(InvoiceSource.CORE, coreInvoiceId)).isEmpty();
        assertThat(projectionRepository.findByCoreInvoiceId(coreInvoiceId)).isEmpty();
    }

    private void sendCoreInvoice(UUID coreInvoiceId, long version, String issuer, String currency) {
        sendCoreInvoice(coreInvoiceId, version, issuer, currency, null);
    }

    private void sendCoreInvoice(UUID coreInvoiceId, long version, String issuer, String currency, UUID projectId) {
        sendCoreInvoice(coreInvoiceId, version, issuer, currency, projectId, null);
    }

    private void sendCoreInvoice(UUID coreInvoiceId, long version, String issuer, String currency, UUID projectId, Map<String, Object> origin) {
        sendCoreInvoice(coreInvoiceId, version, issuer, currency, projectId, origin, null);
    }

    private void sendCoreInvoice(UUID coreInvoiceId, long version, String issuer, String currency, UUID projectId, Map<String, Object> origin, List<String> tags) {
        var data = new java.util.LinkedHashMap<String, Object>();
        if (tags != null) {
            data.put("tags", tags);
        }
        data.put("issuer", issuer);
        data.put("amount", "42.50");
        data.put("description", "Before the end of the month");
        data.put("dueDate", "2026-11-30T12:00:00+01:00");
        data.put("currency", currency);
        var event = new java.util.LinkedHashMap<String, Object>(Map.of(
                "type", "TASK",
                "id", coreInvoiceId,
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
        coreProducer.send(CORE_TASK_TOPIC, coreInvoiceId, jsonMapper.writeValueAsString(event)).join();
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
