package de.kirchrath.andy.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.ElementTaskEventDto;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskPriority;
import de.kirchrath.andy.task.data.entity.TaskSource;
import de.kirchrath.andy.task.data.entity.TaskStatus;
import de.kirchrath.andy.task.data.repository.TaskRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
class ContractTaskEventHandlerIntegrationTest {

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TaskRepository taskRepository;

    private UUID tenantId;
    private final UUID taskId = UUID.randomUUID();
    private final UUID contractId = UUID.randomUUID();
    private final OffsetDateTime due = OffsetDateTime.now().plusDays(30).withNano(0);

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    private ElementTaskEventDto event(String title, OffsetDateTime dueDate, boolean closed) {
        return new ElementTaskEventDto(taskId, contractId, "user-sub", title, dueDate == null ? null : "Until " + dueDate, dueDate, closed);
    }

    /** Sends the event and, as the events of one task are handled in order, waits until the task shows it. */
    private void handle(ElementTaskEventDto event) {
        send(event);
    }

    private void send(ElementTaskEventDto event) {
        var json = """
                {"id": "%s", "sourceId": "%s", "triggeredBy": "user-sub", "title": "%s", "description": %s, "dueDate": %s, "closed": %s}"""
                .formatted(event.id(), event.sourceId(), event.title(),
                        event.description() == null ? "null" : "\"" + event.description() + "\"",
                        event.dueDate() == null ? "null" : "\"" + event.dueDate() + "\"", event.closed());
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                        String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));
        var record = new ProducerRecord<>("andy_contract_task", event.id(), json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("andy-user", "user-sub".getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }

    private void sendMarker(UUID marker) {
        send(new ElementTaskEventDto(marker, marker, "user-sub", "Marker", null, due, false));
    }

    private void awaitTask(java.util.function.Predicate<Task> condition) {
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(task()).matches(t -> t != null && condition.test(t)));
    }

    private Task task() {
        return context.callInTenant(tenantId, () -> taskRepository.findById(taskId).orElse(null));
    }

    @Test
    void thatTheTaskShouldBeCreatedUpdatedClosedAndReopenedWhileNobodyEditedIt() {
        // when
        handle(event("Cancel A", due, false));

        // then
        awaitTask(t -> true);
        assertThat(task()).satisfies(task -> {
            assertThat(task.source()).isEqualTo(TaskSource.CONTRACT);
            assertThat(task.sourceId()).isEqualTo(contractId);
            assertThat(task.triggeredBy()).isEqualTo("user-sub");
            assertThat(task.title()).isEqualTo("Cancel A");
            assertThat(task.dueDate()).isEqualTo(due);
            assertThat(task.priority()).isEqualTo(TaskPriority.NORMAL);
            assertThat(task.status()).isEqualTo(TaskStatus.OPEN);
            assertThat(task.edited()).isFalse();
        });

        // when
        handle(event("Cancel B", due.plusDays(1), false));
        handle(event("Cancel B", null, true));

        // then
        awaitTask(t -> t.status() == TaskStatus.DONE);
        assertThat(task().title()).isEqualTo("Cancel B");
        assertThat(task().status()).isEqualTo(TaskStatus.DONE);
        assertThat(task().completedDate()).isNotNull();

        // when
        handle(event("Cancel C", due.plusDays(2), false));

        // then
        awaitTask(t -> t.status() == TaskStatus.OPEN);
        assertThat(task().status()).isEqualTo(TaskStatus.OPEN);
        assertThat(task().completedDate()).isNull();
        assertThat(task().dueDate()).isEqualTo(due.plusDays(2));
    }

    @Test
    void thatAClosedEventWithoutATaskShouldCreateNothingAndAnEditedTaskShouldStayAsItIs() {
        // when
        handle(event("Cancel A", null, true));
        handle(event("Cancel A", due, false));

        // then
        awaitTask(t -> t.status() == TaskStatus.OPEN && t.title().equals("Cancel A"));

        // given
        context.runInTenant(tenantId, () -> taskRepository.save(taskRepository.findById(taskId).orElseThrow().toBuilder()
                .title("My title").edited(true).build()));

        // when
        handle(event("Cancel B", due.plusDays(5), false));
        handle(event("Cancel B", null, true));
        handle(event("Cancel Z", due.plusDays(6), false));
        var guard = UUID.randomUUID();

        // then
        sendMarker(guard);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(context.callInTenant(tenantId,
                () -> taskRepository.findById(guard).isPresent())).isTrue());
        assertThat(task()).satisfies(task -> {
            assertThat(task.title()).isEqualTo("My title");
            assertThat(task.dueDate()).isEqualTo(due);
            assertThat(task.status()).isEqualTo(TaskStatus.OPEN);
        });
    }

    @Test
    void thatACompletedTaskShouldStartOverOnlyWhenTheElementAsksForALaterDate() {
        // given
        var noDue = UUID.randomUUID();
        handle(event("Cancel A", due, false));
        send(new ElementTaskEventDto(noDue, contractId, "user-sub", "No due", null, null, false));
        awaitTask(t -> true);
        var marker = UUID.randomUUID();
        sendMarker(marker);
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(context.callInTenant(tenantId,
                () -> taskRepository.findById(marker).isPresent())).isTrue());
        context.runInTenant(tenantId, () -> {
            taskRepository.save(taskRepository.findById(taskId).orElseThrow().toBuilder().status(TaskStatus.DONE)
                    .completedDate(OffsetDateTime.now()).edited(true).build());
            taskRepository.save(taskRepository.findById(noDue).orElseThrow().toBuilder().status(TaskStatus.DONE)
                    .completedDate(OffsetDateTime.now()).edited(true).build());
        });

        // when
        handle(event("Cancel B", due.minusDays(1), false));
        handle(event("Cancel B", null, false));
        send(new ElementTaskEventDto(noDue, contractId, "user-sub", "No due", null, due, false));
        var guard = UUID.randomUUID();
        sendMarker(guard);

        // then
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(context.callInTenant(tenantId,
                () -> taskRepository.findById(guard).isPresent())).isTrue());
        assertThat(task()).satisfies(task -> {
            assertThat(task.status()).isEqualTo(TaskStatus.DONE);
            assertThat(task.title()).isEqualTo("Cancel A");
        });
        assertThat(context.callInTenant(tenantId, () -> taskRepository.findById(noDue).orElseThrow()).status()).isEqualTo(TaskStatus.DONE);

        // when
        handle(event("Cancel C", due.plusDays(365), false));

        // then
        awaitTask(t -> t.status() == TaskStatus.OPEN);
        assertThat(task()).satisfies(task -> {
            assertThat(task.title()).isEqualTo("Cancel C");
            assertThat(task.dueDate()).isEqualTo(due.plusDays(365));
            assertThat(task.completedDate()).isNull();
            assertThat(task.edited()).isFalse();
        });
    }
}
