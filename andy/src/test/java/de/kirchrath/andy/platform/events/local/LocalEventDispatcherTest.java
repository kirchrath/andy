package de.kirchrath.andy.platform.events.local;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.events.EventTenant;
import de.kirchrath.andy.platform.events.TestEvent;
import tools.jackson.databind.json.JsonMapper;

class LocalEventDispatcherTest {

    private static final UUID TENANT = UUID.randomUUID();

    static class Probe {

        final List<String> handled = new CopyOnWriteArrayList<>();
        final AtomicInteger calls = new AtomicInteger();
        volatile int failures;

        public void handle(TestEvent event) {
            calls.incrementAndGet();
            if (failures > 0) {
                failures--;
                throw new IllegalStateException("not yet");
            }
            handled.add(event.name());
        }
    }

    private final LocalEventLog log = mock(LocalEventLog.class);
    private final Probe probe = new Probe();
    private LocalEventDispatcher dispatcher;

    private LocalEventDispatcher dispatcher(Duration pollInterval) throws NoSuchMethodException {
        return dispatcher(pollInterval, Duration.ofMillis(10));
    }

    private LocalEventDispatcher dispatcher(Duration pollInterval, Duration retryDelay) throws NoSuchMethodException {
        Method method = Probe.class.getMethod("handle", TestEvent.class);
        var subscription = new LocalSubscription("probe#handle(TestEvent)", List.of("topic"), probe, method, TestEvent.class);
        var properties = new LocalEventBusProperties(1, retryDelay, pollInterval);
        dispatcher = new LocalEventDispatcher(log, JsonMapper.builder().build(), () -> List.of(subscription), properties, new EventTenant(),
                new CurrentUser());
        return dispatcher;
    }

    @AfterEach
    void tearDown() {
        Thread.interrupted();
        if (dispatcher != null) {
            dispatcher.stop();
        }
    }

    @Test
    void thatStartingShouldResultIntoRunningHandlersThatDeliverEventsAndStoppingIntoNone() throws Exception {
        // given
        var event = new LoggedEvent(1, "topic", UUID.randomUUID(), TENANT, null, "{\"name\":\"one\"}");
        var first = new AtomicInteger();
        when(log.next(any(), anyLong(), anyInt())).thenAnswer(invocation ->
                first.getAndIncrement() == 0 ? List.of(event) : List.of());

        // when
        var started = dispatcher(Duration.ofMillis(20));
        assertThat(started.isRunning()).isFalse();
        started.start();

        // then
        assertThat(started.isRunning()).isTrue();
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(probe.handled).containsExactly("one"));

        // when
        started.stop();

        // then
        assertThat(started.isRunning()).isFalse();
    }

    @Test
    void thatWakingShouldResultIntoAHandlerThatSleepsLongBeingBusyAtOnce() throws Exception {
        // given
        var event = new LoggedEvent(1, "topic", UUID.randomUUID(), TENANT, null, "{\"name\":\"late\"}");
        var available = new AtomicInteger();
        when(log.next(any(), anyLong(), anyInt())).thenAnswer(invocation ->
                available.get() > 0 && probe.handled.isEmpty() ? List.of(event) : List.of());
        var started = dispatcher(Duration.ofMinutes(10));
        started.start();
        Thread.sleep(200);

        // when
        available.set(1);
        started.wake();

        // then
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(probe.handled).containsExactly("late"));
    }

    @Test
    void thatAFailingDatabaseShouldResultIntoAHandlerThatTriesAgain() throws Exception {
        // given
        var event = new LoggedEvent(1, "topic", UUID.randomUUID(), TENANT, null, "{\"name\":\"again\"}");
        var calls = new AtomicInteger();
        when(log.next(any(), anyLong(), anyInt())).thenAnswer(invocation -> {
            if (calls.getAndIncrement() == 0) {
                throw new IllegalStateException("database down");
            }
            return probe.handled.isEmpty() ? List.of(event) : List.of();
        });

        // when
        dispatcher(Duration.ofMillis(20)).start();

        // then
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(probe.handled).containsExactly("again"));
    }

    @Test
    void thatStoppingWhileInterruptedShouldResultIntoTheInterruptionKept() throws Exception {
        // given
        when(log.next(any(), anyLong(), anyInt())).thenReturn(List.of());
        var started = dispatcher(Duration.ofMillis(20));
        started.start();

        // when
        Thread.currentThread().interrupt();
        started.stop();

        // then
        assertThat(Thread.interrupted()).isTrue();
        assertThat(started.isRunning()).isFalse();
    }

    @Test
    void thatAHandlerThatFailsOnceShouldResultIntoANewAttemptAfterTheRealDelay() throws Exception {
        // given
        var event = new LoggedEvent(1, "topic", UUID.randomUUID(), TENANT, null, "{\"name\":\"retried\"}");
        probe.failures = 1;
        when(log.next(any(), anyLong(), anyInt())).thenAnswer(invocation ->
                probe.handled.isEmpty() ? List.of(event) : List.of());

        // when
        dispatcher(Duration.ofMillis(20)).start();

        // then
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(probe.handled).containsExactly("retried"));
        assertThat(probe.calls).hasValue(2);
    }

    @Test
    void thatStoppingWhileAHandlerWaitsForANewAttemptShouldResultIntoAHandlerThatEnds() throws Exception {
        // given
        var event = new LoggedEvent(1, "topic", UUID.randomUUID(), TENANT, null, "{\"name\":\"stuck\"}");
        probe.failures = 100;
        when(log.next(any(), anyLong(), anyInt())).thenReturn(List.of(event));
        var started = dispatcher(Duration.ofMillis(20), Duration.ofHours(1));
        started.start();
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(probe.calls).hasValue(1));

        // when
        started.stop();

        // then
        assertThat(started.isRunning()).isFalse();
        assertThat(probe.handled).isEmpty();
    }
}
