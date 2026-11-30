package de.kirchrath.andy.task.inbound;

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

import de.kirchrath.andy.task.config.TestcontainersConfig;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.LifeArea;
import de.kirchrath.andy.task.data.entity.TaskPriority;
import de.kirchrath.andy.task.data.entity.TaskSource;
import de.kirchrath.andy.task.data.entity.OriginSource;
import de.kirchrath.andy.task.data.entity.TaskStatus;
import de.kirchrath.andy.task.data.entity.ProjectProjection;
import de.kirchrath.andy.task.data.entity.ProjectStatus;
import de.kirchrath.andy.task.data.repository.CoreTaskProjectionRepository;
import de.kirchrath.andy.task.data.repository.TaskRepository;
import de.kirchrath.andy.task.data.repository.TaskTagRepository;
import de.kirchrath.andy.task.data.repository.ProjectProjectionRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class CoreTaskEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String CORE_TASK_TOPIC = "andy_core_task";
    private static final String TASK_TOPIC = "andy_task_task";
    private static final String DLT = "andy_task_dlt";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskTagRepository taskTagRepository;

    @Autowired
    private CoreTaskProjectionRepository projectionRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private KafkaTemplate<UUID, String> coreProducer;
    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        taskTagRepository.deleteAll();
        taskRepository.deleteAll();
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
    void thatANewCoreTaskShouldResultIntoAnOpenTaskAndAPublishedTaskEvent() {
        // given
        var coreTaskId = UUID.randomUUID();

        // when
        sendCoreTask(coreTaskId, 0, "Pay the electricity bill", "HIGH");

        // then
        var event = awaitRecord(TASK_TOPIC);
        var task = taskRepository.findBySourceAndSourceId(TaskSource.CORE, coreTaskId).orElseThrow();
        assertThat(task.title()).isEqualTo("Pay the electricity bill");
        assertThat(task.description()).isEqualTo("Before the end of the month");
        assertThat(task.dueDate()).isEqualTo(OffsetDateTime.parse("2026-11-30T12:00:00+01:00"));
        assertThat(task.priority()).isEqualTo(TaskPriority.HIGH);
        assertThat(task.status()).isEqualTo(TaskStatus.OPEN);
        assertThat(task.edited()).isFalse();
        assertThat(task.area()).isEqualTo(LifeArea.WORK);
        assertThat(projectionRepository.findByCoreTaskId(coreTaskId).orElseThrow().version()).isZero();
        assertThat(event.get("id").asString()).isEqualTo(task.id().toString());
        assertThat(event.has("type")).isFalse();
        assertThat(event.get("data").get("title").asString()).isEqualTo("Pay the electricity bill");
        assertThat(event.get("data").get("source").asString()).isEqualTo("CORE");
        assertThat(event.get("data").get("sourceId").asString()).isEqualTo(coreTaskId.toString());
        assertThat(event.get("data").get("area").asString()).isEqualTo("WORK");
        assertThat(event.get("audit").get("version").asLong()).isZero();
    }

    @Test
    void thatANewerVersionOfACoreTaskShouldResultIntoAnUpdatedTask() {
        // given
        var coreTaskId = UUID.randomUUID();
        sendCoreTask(coreTaskId, 0, "Pay the electricity bill", "HIGH");
        awaitRecord(TASK_TOPIC);

        // when
        sendCoreTask(coreTaskId, 1, "Pay the gas bill", "LOW");

        // then
        var event = awaitRecord(TASK_TOPIC);
        var task = taskRepository.findBySourceAndSourceId(TaskSource.CORE, coreTaskId).orElseThrow();
        assertThat(task.title()).isEqualTo("Pay the gas bill");
        assertThat(task.priority()).isEqualTo(TaskPriority.LOW);
        assertThat(task.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreTaskId(coreTaskId).orElseThrow().version()).isEqualTo(1L);
        assertThat(event.get("audit").get("version").asLong()).isEqualTo(1L);
    }

    @Test
    void thatAnOlderOrEqualVersionOfACoreTaskShouldResultIntoAnUnchangedTask() {
        // given
        var coreTaskId = UUID.randomUUID();
        sendCoreTask(coreTaskId, 2, "Pay the electricity bill", "HIGH");
        awaitRecord(TASK_TOPIC);

        // when
        sendCoreTask(coreTaskId, 2, "Same version", "LOW");
        sendCoreTask(coreTaskId, 1, "Older version", "LOW");
        sendCoreTask(coreTaskId, 3, "Newer version", "LOW");

        // then
        var event = awaitRecord(TASK_TOPIC);
        assertThat(event.get("data").get("title").asString()).isEqualTo("Newer version");
        var task = taskRepository.findBySourceAndSourceId(TaskSource.CORE, coreTaskId).orElseThrow();
        assertThat(task.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreTaskId(coreTaskId).orElseThrow().version()).isEqualTo(3L);
    }

    @Test
    void thatACoreTaskWithTagsShouldResultIntoATaskWithTheNormalizedTagsInItsEvent() {
        // given
        var coreTaskId = UUID.randomUUID();

        // when
        sendCoreTask(coreTaskId, 0, "Pay the electricity bill", "HIGH", null, null, List.of("Tax", " #home ", "tax"));

        // then
        var event = awaitRecord(TASK_TOPIC);
        var task = taskRepository.findBySourceAndSourceId(TaskSource.CORE, coreTaskId).orElseThrow();
        assertThat(taskTagRepository.findByTaskId(task.id())).extracting(tag -> tag.tag())
                .containsExactlyInAnyOrder("tax", "home");
        assertThat(event.get("data").get("tags")).extracting(tag -> tag.asString()).containsExactly("home", "tax");
    }

    @Test
    void thatANewerVersionOfACoreTaskShouldReplaceTheTagsUnlessTheTaskWasEdited() {
        // given
        var replaced = UUID.randomUUID();
        var edited = UUID.randomUUID();
        sendCoreTask(replaced, 0, "Pay the electricity bill", "HIGH", null, null, List.of("tax"));
        sendCoreTask(edited, 0, "Pay the gas bill", "HIGH", null, null, List.of("tax"));
        awaitRecords(TASK_TOPIC, 2);
        var editedTask = taskRepository.findBySourceAndSourceId(TaskSource.CORE, edited).orElseThrow();
        taskRepository.save(editedTask.toBuilder().edited(true).build());

        // when
        sendCoreTask(replaced, 1, "Pay the electricity bill", "HIGH", null, null, List.of("home"));
        sendCoreTask(edited, 1, "Pay the gas bill", "HIGH", null, null, List.of("home"));

        // then
        awaitRecord(TASK_TOPIC);
        var replacedTask = taskRepository.findBySourceAndSourceId(TaskSource.CORE, replaced).orElseThrow();
        assertThat(taskTagRepository.findByTaskId(replacedTask.id())).extracting(tag -> tag.tag())
                .containsExactly("home");
        assertThat(taskTagRepository.findByTaskId(editedTask.id())).extracting(tag -> tag.tag())
                .containsExactly("tax");
    }

    @Test
    void thatANewerVersionOfAnEditedTaskShouldResultIntoTheKeptUserChanges() {
        // given
        var coreTaskId = UUID.randomUUID();
        sendCoreTask(coreTaskId, 0, "Pay the electricity bill", "HIGH");
        awaitRecord(TASK_TOPIC);
        var task = taskRepository.findBySourceAndSourceId(TaskSource.CORE, coreTaskId).orElseThrow();
        taskRepository.save(task.toBuilder().title("Edited by the user").edited(true).build());

        // when
        sendCoreTask(coreTaskId, 1, "Pay the gas bill", "LOW");

        // then
        await().atMost(TIMEOUT).until(
                () -> projectionRepository.findByCoreTaskId(coreTaskId).orElseThrow().version() == 1L);
        assertThat(taskRepository.findById(task.id())).get().extracting(Task::title).isEqualTo("Edited by the user");
        assertThat(KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(1)).count()).isZero();
    }

    @Test
    void thatACoreTaskWithAProjectShouldResultIntoTaskWithThatProjectUnlessItWasRejected() {
        // given
        var projectId = UUID.randomUUID();
        var rejectedId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, rejectedId, 1, LifeArea.WORK, ProjectStatus.REJECTED));
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 1, LifeArea.WORK, ProjectStatus.ACTIVE));
        var withProject = UUID.randomUUID();
        var withRejected = UUID.randomUUID();

        // when
        sendCoreTask(withProject, 0, "Pay the electricity bill", "HIGH", projectId);
        sendCoreTask(withRejected, 0, "Pay the electricity bill", "HIGH", rejectedId);

        // then
        await().atMost(TIMEOUT).until(
                () -> taskRepository.findBySourceAndSourceId(TaskSource.CORE, withRejected).isPresent());
        assertThat(taskRepository.findBySourceAndSourceId(TaskSource.CORE, withProject).orElseThrow().projectId())
                .isEqualTo(projectId);
        assertThat(taskRepository.findBySourceAndSourceId(TaskSource.CORE, withRejected).orElseThrow().projectId())
                .isNull();
    }

    @Test
    void thatANewerVersionOfACoreTaskShouldResultIntoTheProjectOfThatVersionUnlessTheTaskWasEdited() {
        // given
        var projectId = UUID.randomUUID();
        var coreTaskId = UUID.randomUUID();
        var editedId = UUID.randomUUID();
        sendCoreTask(coreTaskId, 0, "Pay the electricity bill", "HIGH");
        sendCoreTask(editedId, 0, "Pay the electricity bill", "HIGH");
        awaitRecords(TASK_TOPIC, 2);
        var edited = taskRepository.findBySourceAndSourceId(TaskSource.CORE, editedId).orElseThrow();
        taskRepository.save(edited.toBuilder().edited(true).build());

        // when
        sendCoreTask(coreTaskId, 1, "Pay the electricity bill", "HIGH", projectId);
        sendCoreTask(editedId, 1, "Pay the electricity bill", "HIGH", projectId);

        // then
        await().atMost(TIMEOUT).until(
                () -> projectionRepository.findByCoreTaskId(editedId).orElseThrow().version() == 1L);
        assertThat(taskRepository.findBySourceAndSourceId(TaskSource.CORE, coreTaskId).orElseThrow().projectId())
                .isEqualTo(projectId);
        assertThat(taskRepository.findBySourceAndSourceId(TaskSource.CORE, editedId).orElseThrow().projectId())
                .isNull();
    }

    @Test
    void thatACoreTaskWithAnEmailOriginShouldResultIntoTaskWithSourceSenderAndSubject() {
        // given
        var coreTaskId = UUID.randomUUID();
        var origin = Map.<String, Object>of("source", "MAIL", "from", "Power company <billing@power.test>", "subject", "Invoice 4711");

        // when
        sendCoreTask(coreTaskId, 0, "Pay the electricity bill", "HIGH", null, origin);

        // then
        var event = awaitRecord(TASK_TOPIC);
        var task = taskRepository.findBySourceAndSourceId(TaskSource.CORE, coreTaskId).orElseThrow();
        assertThat(task.originSource()).isEqualTo(OriginSource.MAIL);
        assertThat(task.originFrom()).isEqualTo("Power company <billing@power.test>");
        assertThat(task.originSubject()).isEqualTo("Invoice 4711");
        assertThat(event.get("data").get("origin").get("source").asString()).isEqualTo("MAIL");
        assertThat(event.get("data").get("origin").get("from").asString()).isEqualTo("Power company <billing@power.test>");
    }

    @Test
    void thatACoreTaskWithoutOriginShouldResultIntoTaskWithoutOrigin() {
        // given
        var coreTaskId = UUID.randomUUID();

        // when
        sendCoreTask(coreTaskId, 0, "Pay the electricity bill", "HIGH");

        // then
        awaitRecord(TASK_TOPIC);
        var task = taskRepository.findBySourceAndSourceId(TaskSource.CORE, coreTaskId).orElseThrow();
        assertThat(task.originSource()).isNull();
    }

    @Test
    void thatAnUnreadableCoreTaskShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreTaskId = UUID.randomUUID();

        // when
        coreProducer.send(new ProducerRecord<>(CORE_TASK_TOPIC, coreTaskId, "no json")).join();

        // then
        var record = awaitRecords(DLT).getFirst();
        assertThat(record).isEqualTo("no json");
        assertThat(projectionRepository.findByCoreTaskId(coreTaskId)).isEmpty();
    }

    @Test
    void thatAFailingCoreTaskShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreTaskId = UUID.randomUUID();

        // when
        sendCoreTask(coreTaskId, 0, null, "HIGH");

        // then
        var event = jsonMapper.readTree(awaitRecords(DLT).getFirst());
        assertThat(event.get("id").asString()).isEqualTo(coreTaskId.toString());
        assertThat(taskRepository.findBySourceAndSourceId(TaskSource.CORE, coreTaskId)).isEmpty();
        assertThat(projectionRepository.findByCoreTaskId(coreTaskId)).isEmpty();
    }

    private void sendCoreTask(UUID coreTaskId, long version, String title, String priority) {
        sendCoreTask(coreTaskId, version, title, priority, null);
    }

    private void sendCoreTask(UUID coreTaskId, long version, String title, String priority, UUID projectId) {
        sendCoreTask(coreTaskId, version, title, priority, projectId, null);
    }

    private void sendCoreTask(UUID coreTaskId, long version, String title, String priority, UUID projectId, Map<String, Object> origin) {
        sendCoreTask(coreTaskId, version, title, priority, projectId, origin, null);
    }

    private void sendCoreTask(UUID coreTaskId, long version, String title, String priority, UUID projectId, Map<String, Object> origin, List<String> tags) {
        var data = new java.util.LinkedHashMap<String, Object>();
        if (tags != null) {
            data.put("tags", tags);
        }
        data.put("title", title);
        data.put("description", "Before the end of the month");
        data.put("dueDate", "2026-11-30T12:00:00+01:00");
        data.put("priority", priority);
        var event = new java.util.LinkedHashMap<String, Object>(Map.of(
                "type", "TASK",
                "id", coreTaskId,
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
        coreProducer.send(CORE_TASK_TOPIC, coreTaskId, jsonMapper.writeValueAsString(event)).join();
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
