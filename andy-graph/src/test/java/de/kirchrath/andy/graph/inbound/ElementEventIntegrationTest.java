package de.kirchrath.andy.graph.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.UUID;

import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import de.kirchrath.andy.graph.EventFactory;
import de.kirchrath.andy.graph.config.TestcontainersConfig;
import de.kirchrath.andy.graph.data.entity.NodeKind;
import de.kirchrath.andy.graph.data.repository.GraphEdgeRepository;
import de.kirchrath.andy.graph.data.repository.GraphNodeRepository;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class ElementEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final EventFactory events = new EventFactory();

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private GraphNodeRepository nodes;

    @Autowired
    private GraphEdgeRepository edges;

    private KafkaTemplate<UUID, String> producer;

    @BeforeEach
    void setUp() {
        edges.deleteAll();
        nodes.deleteAll();
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                KafkaTestUtils.producerProps(bootstrapServers), new UUIDSerializer(), new StringSerializer()));
    }

    @AfterEach
    void tearDown() {
        producer.destroy();
    }

    @Test
    void thatTheEventsOfEachTopicShouldResultIntoNodesOfTheirKind() {
        // given
        var task = UUID.randomUUID();
        var note = UUID.randomUUID();
        var appointment = UUID.randomUUID();
        var alert = UUID.randomUUID();
        var invoice = UUID.randomUUID();
        var contract = UUID.randomUUID();
        var shoppingItem = UUID.randomUUID();
        var project = UUID.randomUUID();

        // when
        send("andy_task_task", task, events.taskJson(task, 0, "WORK", "Task", "OPEN", null, project, "tax"));
        send("andy_note_note", note, json(events.note(note, 0, "WORK", "Note", "ACTIVE", EventFactory.CREATED, null)));
        send("andy_appointment_appointment", appointment, """
                {"id": "%s", "audit": {"createdDate": "2026-11-20T10:00:00Z", "lastModifiedDate": "2026-11-20T10:00:00Z",
                 "version": 0}, "data": {"area": "WORK", "title": "Appointment", "status": "SCHEDULED",
                 "start": "2026-12-01T09:00:00Z", "allDay": false, "tags": []}}""".formatted(appointment));
        send("andy_alert_alert", alert, """
                {"id": "%s", "audit": {"createdDate": "2026-11-20T10:00:00Z", "lastModifiedDate": "2026-11-20T10:00:00Z",
                 "version": 0}, "data": {"area": "WORK", "title": "Alert", "status": "OPEN", "tags": []}}"""
                .formatted(alert));
        send("andy_invoice_invoice", invoice, """
                {"id": "%s", "audit": {"createdDate": "2026-11-20T10:00:00Z", "lastModifiedDate": "2026-11-20T10:00:00Z",
                 "version": 0}, "data": {"area": "WORK", "issuer": "Invoice", "amount": 1, "currency": "EUR",
                 "status": "OPEN", "source": "CORE", "edited": false, "tags": []}}""".formatted(invoice));
        send("andy_contract_contract", contract, """
                {"id": "%s", "audit": {"createdDate": "2026-11-20T10:00:00Z", "lastModifiedDate": "2026-11-20T10:00:00Z",
                 "version": 0}, "data": {"area": "WORK", "counterparty": "Partner", "title": "Contract",
                 "status": "ACTIVE", "source": "CORE", "edited": false, "tags": []}}""".formatted(contract));
        send("andy_shopping_item", shoppingItem, """
                {"id": "%s", "audit": {"createdDate": "2026-11-20T10:00:00Z", "lastModifiedDate": "2026-11-20T10:00:00Z",
                 "version": 0}, "data": {"area": "WORK", "name": "Milk", "status": "OPEN", "source": "CORE",
                 "edited": false}}""".formatted(shoppingItem));
        send("andy_project_project", project, """
                {"id": "%s", "audit": {"createdDate": "2026-11-20T10:00:00Z", "lastModifiedDate": "2026-11-20T10:00:00Z",
                 "version": 0}, "data": {"area": "WORK", "name": "Project", "status": "ACTIVE"}}""".formatted(project));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(nodes.findById(task)).get().extracting("kind").isEqualTo(NodeKind.TASK);
            assertThat(nodes.findById(note)).get().extracting("kind").isEqualTo(NodeKind.NOTE);
            assertThat(nodes.findById(appointment)).get().extracting("kind").isEqualTo(NodeKind.APPOINTMENT);
            assertThat(nodes.findById(alert)).get().extracting("kind").isEqualTo(NodeKind.ALERT);
            assertThat(nodes.findById(invoice)).get().extracting("kind").isEqualTo(NodeKind.INVOICE);
            assertThat(nodes.findById(contract)).get().extracting("kind").isEqualTo(NodeKind.CONTRACT);
            assertThat(nodes.findById(shoppingItem)).get().extracting("kind").isEqualTo(NodeKind.SHOPPING_ITEM);
            assertThat(nodes.findById(project)).get().extracting("kind").isEqualTo(NodeKind.PROJECT);
        });
    }

    private String json(Object event) {
        return tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(event);
    }

    private void send(String topic, UUID id, String json) {
        producer.send(topic, id, json).join();
    }
}
