package de.kirchrath.andy.target;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.appointment.api.AppointmentStatusDto;
import de.kirchrath.andy.notification.data.entity.Notification;
import de.kirchrath.andy.notification.data.repository.NotificationRepository;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.target.data.entity.Target;
import de.kirchrath.andy.target.data.entity.TargetKind;
import de.kirchrath.andy.target.data.entity.TargetSync;
import de.kirchrath.andy.target.data.entity.TargetSyncStatus;
import de.kirchrath.andy.target.data.repository.TargetRepository;
import de.kirchrath.andy.target.data.repository.TargetSyncRepository;
import de.kirchrath.andy.target.services.TargetSyncApplicationService;
import de.kirchrath.andy.task.api.TaskPriorityDto;
import de.kirchrath.andy.task.api.TaskStatusDto;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** A calendar server (JDK HTTP server): what the targets receive, when, and what happens if it fails. */
@SpringBootTest
@Import(TestcontainersConfig.class)
class TargetSyncIntegrationTest {

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantEncryption encryption;

    @Autowired
    private TargetRepository targetRepository;

    @Autowired
    private TargetSyncRepository syncRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private TargetSyncApplicationService service;

    @MockitoBean
    private Push push;

    private HttpServer server;
    private final AtomicInteger status = new AtomicInteger(201);
    private final List<String> requests = Collections.synchronizedList(new ArrayList<>());
    private UUID tenantId;
    private final String owner = UUID.randomUUID().toString();

    @BeforeEach
    void setUp() throws IOException {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath() + " "
                    + exchange.getRequestHeaders().getFirst("If-Match") + "\n" + body);
            exchange.sendResponseHeaders(status.get(), -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void thatAnElementShouldGoToTheTargetOfItsTriggererAndLaterChangesShouldUpdateIt() {
        // given
        var target = target(TargetKind.TASK, owner, false);
        var id = UUID.randomUUID();

        // when
        run(() -> service.collect(Events.task(id, 1, owner, "Taxes", TaskPriorityDto.HIGH, TaskStatusDto.OPEN)));
        run(service::send);

        // then
        assertThat(requests).singleElement().satisfies(request -> {
            assertThat(request.replace("\r\n ", "")).startsWith("PUT /cal/" + id + ".ics null\n").contains("SUMMARY:Taxes", "BEGIN:VTODO",
                    "URL:https://andy.internal/t/" + tenantId + "/tasks/" + id);
        });
        assertThat(sync(target, id)).extracting(TargetSync::status, TargetSync::transferred, TargetSync::attempts)
                .containsExactly(TargetSyncStatus.DONE, true, 0);
        assertThat(sync(target, id).transferredDate()).isNotNull();

        // when nothing is due, an old event arrives and a newer one
        requests.clear();
        run(service::send);
        run(() -> service.collect(Events.task(id, 1, owner, "Old", TaskPriorityDto.HIGH, TaskStatusDto.OPEN)));
        run(service::send);
        assertThat(requests).isEmpty();
        run(() -> service.collect(Events.task(id, 2, owner, "Taxes done", TaskPriorityDto.HIGH, TaskStatusDto.DONE)));
        run(service::send);

        // then the target is updated, not created
        assertThat(requests).singleElement().satisfies(request -> assertThat(request)
                .startsWith("PUT /cal/" + id + ".ics *\n").contains("SUMMARY:Taxes done", "STATUS:COMPLETED"));
    }

    @Test
    void thatElementsWithoutATriggererOrATargetOfTheirKindShouldGoNowhere() {
        // given
        target(TargetKind.TASK, owner, false);

        // when
        run(() -> service.collect(Events.task(UUID.randomUUID(), 1, null, "A", TaskPriorityDto.LOW, TaskStatusDto.OPEN)));
        run(() -> service.collect(Events.task(UUID.randomUUID(), 1, "other", "B", TaskPriorityDto.LOW, TaskStatusDto.OPEN)));
        run(() -> service.collect(Events.appointment(UUID.randomUUID(), 1, owner, "C", false,
                AppointmentStatusDto.SCHEDULED)));
        run(service::send);

        // then
        assertThat(requests).isEmpty();
        assertThat(context.callInTenant(tenantId, () -> syncRepository.findAll())).isEmpty();
    }

    @Test
    void thatAnAppointmentShouldGoToTheAppointmentTarget() {
        // given
        target(TargetKind.APPOINTMENT, owner, false);
        var id = UUID.randomUUID();

        // when
        run(() -> service.collect(Events.appointment(id, 1, owner, "Dentist", false, AppointmentStatusDto.SCHEDULED)));
        run(service::send);

        // then
        assertThat(requests).singleElement().satisfies(request -> assertThat(request.replace("\r\n ", "")).contains("BEGIN:VEVENT",
                "URL:https://andy.internal/t/" + tenantId + "/appointments/" + id));
    }

    @Test
    void thatAnElementDeletedInTheTargetShouldBeGoneAndNotCreatedAgain() {
        // given
        var target = target(TargetKind.TASK, owner, false);
        var id = UUID.randomUUID();
        run(() -> service.collect(Events.task(id, 1, owner, "Taxes", TaskPriorityDto.LOW, TaskStatusDto.OPEN)));
        run(service::send);
        status.set(412);
        run(() -> service.collect(Events.task(id, 2, owner, "Taxes 2", TaskPriorityDto.LOW, TaskStatusDto.OPEN)));

        // when
        run(service::send);

        // then
        assertThat(sync(target, id)).extracting(TargetSync::status, TargetSync::transferred)
                .containsExactly(TargetSyncStatus.GONE, true);
        requests.clear();
        run(() -> service.collect(Events.task(id, 3, owner, "Taxes 3", TaskPriorityDto.LOW, TaskStatusDto.OPEN)));
        run(service::send);
        assertThat(requests).isEmpty();
        assertThat(sync(target, id).status()).isEqualTo(TargetSyncStatus.GONE);
    }

    @Test
    void thatARefusedSignInShouldPauseTheTargetAndNotifyTheOwnerAndAFixedTargetShouldSendAgain() {
        // given
        var target = target(TargetKind.TASK, owner, false);
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        status.set(401);
        run(() -> service.collect(Events.task(first, 1, owner, "A", TaskPriorityDto.LOW, TaskStatusDto.OPEN)));
        run(() -> service.collect(Events.task(second, 1, owner, "B", TaskPriorityDto.LOW, TaskStatusDto.OPEN)));

        // when
        run(service::send);

        // then
        assertThat(requests).hasSize(1);
        assertThat(context.callInTenant(tenantId, () -> targetRepository.findById(target.id())).orElseThrow().paused())
                .isTrue();
        assertThat(notifications()).singleElement().satisfies(notification -> {
            assertThat(notification.kind()).isEqualTo(NotificationKind.TARGET_RECONNECT);
            assertThat(notification.recipient()).isEqualTo(owner);
            assertThat(notification.subjectId()).isEqualTo(target.id());
        });

        // when it stays paused, nothing is sent; once resumed and due, it is
        status.set(201);
        run(service::send);
        assertThat(requests).hasSize(1);
        context.runInTenant(tenantId, () -> {
            targetRepository.save(targetRepository.findById(target.id()).orElseThrow().toBuilder().paused(false).build());
            syncRepository.saveAll(syncRepository.findAll().stream()
                    .map(sync -> sync.toBuilder().nextAttempt(OffsetDateTime.now().minusMinutes(1)).build()).toList());
        });
        run(service::send);
        assertThat(requests).hasSize(3);
        assertThat(sync(target, first).status()).isEqualTo(TargetSyncStatus.DONE);
    }

    @Test
    void thatAFailedTryShouldWaitLongerEachTimeAndKeepTheReason() {
        // given
        var target = target(TargetKind.TASK, owner, false);
        var id = UUID.randomUUID();
        status.set(500);
        run(() -> service.collect(Events.task(id, 1, owner, "A", TaskPriorityDto.LOW, TaskStatusDto.OPEN)));

        // when
        run(service::send);

        // then
        var failed = sync(target, id);
        assertThat(failed).extracting(TargetSync::status, TargetSync::attempts)
                .containsExactly(TargetSyncStatus.FAILED, 1);
        assertThat(failed.failure()).contains("status 500");
        assertThat(Duration.between(OffsetDateTime.now(), failed.nextAttempt()).toSeconds()).isBetween(100L, 125L);
        assertThat(notifications()).isEmpty();
        assertThat(context.callInTenant(tenantId, () -> targetRepository.findById(target.id())).orElseThrow().paused())
                .isFalse();

        // when it is not due yet, nothing is sent; when due, the wait doubles
        requests.clear();
        run(service::send);
        assertThat(requests).isEmpty();
        context.runInTenant(tenantId, () -> syncRepository.save(failed.toBuilder()
                .nextAttempt(OffsetDateTime.now().minusMinutes(1)).attempts(10).build()));
        run(service::send);
        assertThat(Duration.between(OffsetDateTime.now(), sync(target, id).nextAttempt()).toMinutes()).isBetween(58L, 60L);
        context.runInTenant(tenantId, () -> syncRepository.save(sync(target, id).toBuilder()
                .nextAttempt(OffsetDateTime.now().minusMinutes(1)).attempts(25).build()));
        run(service::send);
        assertThat(Duration.between(OffsetDateTime.now(), sync(target, id).nextAttempt()).toMinutes()).isBetween(58L, 60L);
    }

    @Test
    void thatAPausedTargetShouldCollectAndAnUnusableTargetShouldNotHoldUpTheOthers() {
        // given
        var paused = target(TargetKind.APPOINTMENT, owner, true);
        var brokenOwner = UUID.randomUUID().toString();
        var broken = target(TargetKind.TASK, brokenOwner, false);
        context.runInTenant(tenantId, () -> targetRepository.save(broken.toBuilder().url("not a url").build()));
        run(() -> service.collect(Events.task(UUID.randomUUID(), 1, brokenOwner, "A", TaskPriorityDto.LOW, TaskStatusDto.OPEN)));
        var id = UUID.randomUUID();

        // when
        run(() -> service.collect(Events.appointment(id, 1, owner, "Dentist", false, AppointmentStatusDto.SCHEDULED)));
        run(service::send);

        // then
        assertThat(requests).isEmpty();
        assertThat(sync(paused, id).status()).isEqualTo(TargetSyncStatus.PENDING);
    }

    @Test
    void thatAnItemOfTheShoppingListShouldGoToEveryShoppingTargetAndBeRemovedThereWhenDeleted() {
        // given two targets, an item that is checked unseen, one deleted unseen, and a stale event
        var first = target(TargetKind.SHOPPING, owner, false);
        var second = target(TargetKind.SHOPPING, UUID.randomUUID().toString(), false);
        var milk = UUID.randomUUID();
        var bread = UUID.randomUUID();
        var eggs = UUID.randomUUID();
        run(() -> service.collect(Events.shopping(milk, 1, "Milk", 2, false, false)));
        run(() -> service.collect(Events.shopping(milk, 1, "Old milk", 1, false, false)));
        run(() -> service.collect(Events.shopping(bread, 1, "Bread", 1, true, false)));
        run(() -> service.collect(Events.shopping(eggs, 1, "Eggs", 1, false, true)));

        // when it is sent, both targets get the open item, whoever triggered it
        run(service::send);

        // then
        assertThat(requests).hasSize(2).allSatisfy(request -> assertThat(request.replace("\r\n ", ""))
                .startsWith("PUT /cal/" + milk + ".ics null\n").contains("SUMMARY:2× Milk", "BEGIN:VTODO",
                        "URL:https://andy.internal/t/" + tenantId + "/shopping"));
        assertThat(sync(first, milk).transferred()).isTrue();

        // when it is checked, and then an item that was never sent is deleted
        requests.clear();
        run(() -> service.collect(Events.shopping(milk, 2, "Milk", 2, true, false)));
        run(() -> service.collect(Events.shopping(bread, 2, "Bread", 1, false, false)));
        run(() -> service.collect(Events.shopping(bread, 2, "Bread", 1, false, true)));
        run(service::send);

        // then the checked one is completed and the other is not sent at all
        assertThat(requests).hasSize(2).allSatisfy(request -> assertThat(request).startsWith("PUT /cal/" + milk + ".ics *\n")
                .contains("STATUS:COMPLETED"));
        assertThat(context.callInTenant(tenantId, () -> syncRepository.findByTargetIdAndElementId(first.id(), bread))).isEmpty();

        // when the event of the checked one is delivered again, nothing is sent again
        requests.clear();
        run(() -> service.collect(Events.shopping(milk, 2, "Milk", 2, true, false)));
        run(service::send);
        assertThat(requests).isEmpty();

        // when the checked one is deleted, it is deleted in the targets
        run(() -> service.collect(Events.shopping(milk, 2, "Milk", 2, true, true)));
        run(service::send);
        run(() -> service.collect(Events.shopping(milk, 3, "Milk", 2, false, false)));
        run(service::send);

        // then
        assertThat(requests).hasSize(2).allSatisfy(request -> assertThat(request).startsWith("DELETE /cal/" + milk + ".ics"));
        assertThat(sync(first, milk).status()).isEqualTo(TargetSyncStatus.GONE);
    }

    private Target target(TargetKind kind, String member, boolean paused) {
        return context.callInTenant(tenantId, () -> targetRepository.save(Target.builder()
                .owner(member)
                .type(de.kirchrath.andy.target.data.entity.TargetType.CALDAV)
                .kind(kind)
                .name("Work")
                .url("http://127.0.0.1:" + server.getAddress().getPort() + "/cal/")
                .username("me")
                .password(encryption.encrypt("secret"))
                .paused(paused)
                .build()));
    }

    private TargetSync sync(Target target, UUID elementId) {
        return context.callInTenant(tenantId, () -> syncRepository.findByTargetIdAndElementId(target.id(), elementId))
                .orElseThrow();
    }

    private List<Notification> notifications() {
        return context.callInTenant(tenantId, () -> notificationRepository.findAll());
    }

    private void run(Runnable action) {
        context.runInTenant(tenantId, action);
    }
}
