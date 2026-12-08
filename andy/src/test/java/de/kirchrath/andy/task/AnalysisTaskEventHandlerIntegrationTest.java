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
class AnalysisTaskEventHandlerIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private de.kirchrath.andy.task.services.TaskTags taskTags;

    @Autowired
    private org.springframework.transaction.support.TransactionTemplate transactionTemplate;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatATaskOfTheAnalysisDeliveredTwiceShouldResultIntoOneOpenTaskOfTheInput() {
        // given
        var id = UUID.randomUUID();
        var inputId = UUID.randomUUID();
        var otherId = UUID.randomUUID();
        var sourceId = UUID.randomUUID();
        var project = UUID.randomUUID();
        var json = """
                {"id": "%s", "inputId": "%s", "title": "Buy milk", "description": "Two litres",
                 "dueDate": "2026-12-08T10:00:00Z", "priority": "HIGH", "tags": ["Home", "#home", "Family"], "projectId": "%s"}""".formatted(id, inputId, project);
        var other = """
                {"id": "%s", "inputId": "%s", "title": "Other", "priority": "LOW", "origin": {"sourceId": "%s", "from": "a@andy.test", "subject": "Hi"}}""".formatted(otherId, inputId, sourceId);

        // when
        send(id, json);
        send(id, json);
        send(UUID.randomUUID(), other);

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(count()).isEqualTo(2));
        var task = context.callInTenant(tenantId, () -> taskRepository.findById(id)).orElseThrow();
        assertThat(task).extracting(Task::source, Task::sourceId, Task::title, Task::description, Task::priority,
                Task::status, Task::edited)
                .containsExactly(TaskSource.MANUAL, inputId, "Buy milk", "Two litres", TaskPriority.HIGH,
                        TaskStatus.OPEN, false);
        assertThat(context.callInTenant(tenantId, () -> tagsOf(task))).containsExactly("family", "home");
        assertThat(task.dueDate()).isEqualTo("2026-12-08T10:00:00Z");
        assertThat(task.projectId()).isEqualTo(project);
        var fromMail = context.callInTenant(tenantId, () -> taskRepository.findById(otherId)).orElseThrow();
        assertThat(fromMail.source()).isEqualTo(TaskSource.MAIL);
        assertThat(fromMail.originSourceId()).isEqualTo(sourceId);
        assertThat(fromMail.originFrom()).isEqualTo("a@andy.test");
        assertThat(fromMail.originSubject()).isEqualTo("Hi");
        assertThat(task.source()).isEqualTo(TaskSource.MANUAL);
        assertThat(task.originSourceId()).isNull();
        assertThat(count()).isEqualTo(2);
    }

    private java.util.List<String> tagsOf(Task task) {
        return transactionTemplate.execute(status -> taskTags.load(task).tags());
    }

    private long count() {
        return context.callInTenant(tenantId, () -> taskRepository.count());
    }

    private void send(UUID key, String json) {
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                        String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));
        var record = new ProducerRecord<>("andy_analysis_task", key, json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("andy-user", "user-sub".getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }
}
