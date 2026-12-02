package de.kirchrath.andy.ask.inbound;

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

import de.kirchrath.andy.ask.EventFactory;
import de.kirchrath.andy.ask.config.TestcontainersConfig;
import de.kirchrath.andy.ask.data.entity.ElementKind;
import de.kirchrath.andy.ask.data.repository.AskElementRepository;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class ElementEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final EventFactory events = new EventFactory();

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private AskElementRepository nodes;

    private KafkaTemplate<UUID, String> producer;

    @BeforeEach
    void setUp() {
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
        send("andy_shopping_item", shoppingItem, """
                {"id": "%s", "audit": {"createdDate": "2026-11-20T10:00:00Z", "lastModifiedDate": "2026-11-20T10:00:00Z",
                 "version": 0}, "data": {"area": "WORK", "name": "Milk", "status": "OPEN", "source": "CORE",
                 "edited": false}}""".formatted(shoppingItem));
        send("andy_project_project", project, """
                {"id": "%s", "audit": {"createdDate": "2026-11-20T10:00:00Z", "lastModifiedDate": "2026-11-20T10:00:00Z",
                 "version": 0}, "data": {"area": "WORK", "name": "Project", "status": "ACTIVE"}}""".formatted(project));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(nodes.findById(task)).get().extracting("kind").isEqualTo(ElementKind.TASK);
            assertThat(nodes.findById(note)).get().extracting("kind").isEqualTo(ElementKind.NOTE);
            assertThat(nodes.findById(appointment)).get().extracting("kind").isEqualTo(ElementKind.APPOINTMENT);
            assertThat(nodes.findById(alert)).get().extracting("kind").isEqualTo(ElementKind.ALERT);
            assertThat(nodes.findById(shoppingItem)).get().extracting("kind").isEqualTo(ElementKind.SHOPPING_ITEM);
            assertThat(nodes.findById(project)).get().extracting("kind").isEqualTo(ElementKind.PROJECT);
        });
    }

    private String json(Object event) {
        return tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(event);
    }

    private void send(String topic, UUID id, String json) {
        producer.send(topic, id, json).join();
    }
}
