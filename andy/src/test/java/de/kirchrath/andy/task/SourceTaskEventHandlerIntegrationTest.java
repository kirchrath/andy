package de.kirchrath.andy.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskPriority;
import de.kirchrath.andy.task.data.entity.TaskSource;
import de.kirchrath.andy.task.data.entity.TaskStatus;
import de.kirchrath.andy.task.data.repository.TaskRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
class SourceTaskEventHandlerIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TaskRepository taskRepository;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatTheTasksOfACalendarShouldBeCreatedChangedProtectedAndCompleted() {
        // given
        var id = UUID.randomUUID();
        var sourceId = UUID.randomUUID();
        var unknown = UUID.randomUUID();
        var done = UUID.randomUUID();
        var removed = UUID.randomUUID();

        // when the consumer is ready and the task is created
        await().atMost(TIMEOUT).pollInterval(Duration.ofSeconds(1)).untilAsserted(() -> {
            send(id, task(id, sourceId, 1, "Taxes", "HIGH", false));
            assertThat(revisionOf(id)).isEqualTo(1L);
        });
        send(unknown, deleted(unknown, sourceId, 1));
        send(done, task(done, sourceId, 1, "Finished", "NORMAL", true));
        send(removed, task(removed, sourceId, 1, "Removed", "LOW", false));
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisionOf(removed)).isEqualTo(1L));
        send(removed, deleted(removed, sourceId, 2));
        send(id, task(id, sourceId, 2, "Taxes 2", "LOW", true));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisionOf(id)).isEqualTo(2L));
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisionOf(removed)).isEqualTo(2L));
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisionOf(done)).isEqualTo(1L));
        assertThat(count()).isEqualTo(3);
        assertThat(find(id)).extracting(Task::source, Task::sourceId, Task::originSourceId, Task::title,
                Task::description, Task::priority, Task::status, Task::edited)
                .containsExactly(TaskSource.CALENDAR, id, sourceId, "Taxes 2", "Text", TaskPriority.LOW, TaskStatus.DONE,
                        false);
        assertThat(find(id).completedDate()).isNotNull();
        assertThat(find(done).status()).isEqualTo(TaskStatus.DONE);
        assertThat(find(removed).status()).isEqualTo(TaskStatus.DONE);

        // when an old revision arrives
        send(id, task(id, sourceId, 1, "Stale", "HIGH", false));

        // then
        await().during(Duration.ofSeconds(2)).atMost(TIMEOUT).untilAsserted(() -> assertThat(find(id).title()).isEqualTo("Taxes 2"));

        // when the source reopens it, a member edits it, the source changes and deletes it
        send(id, task(id, sourceId, 3, "Taxes 3", "HIGH", false));
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisionOf(id)).isEqualTo(3L));
        assertThat(find(id)).extracting(Task::status, Task::completedDate).containsExactly(TaskStatus.OPEN, null);
        context.runInTenant(tenantId, () -> taskRepository.save(find(id).toBuilder().edited(true).build()));
        send(id, task(id, sourceId, 4, "Overwritten", "LOW", false));
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisionOf(id)).isEqualTo(4L));
        assertThat(find(id).title()).isEqualTo("Taxes 3");
        send(id, deleted(id, sourceId, 5));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisionOf(id)).isEqualTo(5L));
        assertThat(find(id).status()).isEqualTo(TaskStatus.DONE);
    }

    private Task find(UUID id) {
        return context.callInTenant(tenantId, () -> taskRepository.findById(id)).orElseThrow();
    }

    private Long revisionOf(UUID id) {
        return context.callInTenant(tenantId, () -> taskRepository.findById(id)).map(Task::sourceRevision).orElse(null);
    }

    private long count() {
        return context.callInTenant(tenantId, () -> taskRepository.count());
    }

    private static String task(UUID id, UUID sourceId, int revision, String title, String priority, boolean completed) {
        return """
                {"id": "%s", "sourceId": "%s", "revision": %d, "deleted": false, "title": "%s", "description": "Text",
                 "dueDate": "2026-12-20T00:00:00Z", "priority": "%s", "completed": %s}"""
                .formatted(id, sourceId, revision, title, priority, completed);
    }

    private static String deleted(UUID id, UUID sourceId, int revision) {
        return """
                {"id": "%s", "sourceId": "%s", "revision": %d, "deleted": true, "completed": false}""".formatted(id, sourceId, revision);
    }

    private void send(UUID key, String json) {
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                        String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));
        var record = new ProducerRecord<>("andy_source_task", key, json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("andy-user", "user-sub".getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }
}
