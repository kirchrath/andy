package de.kirchrath.andy.platform.events.local;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.events.EventTenant;
import de.kirchrath.andy.platform.events.TestEvent;
import tools.jackson.databind.json.JsonMapper;

class LocalEventConsumerTest {

    static class Probe {

        final List<String> handled = new ArrayList<>();
        final List<UUID> tenants = new ArrayList<>();
        final List<String> users = new ArrayList<>();
        EventTenant eventTenant;
        CurrentUser currentUser;
        int failuresLeft;
        Throwable failure = new IllegalStateException("boom");

        public void handle(TestEvent event) throws Throwable {
            if (failuresLeft > 0) {
                failuresLeft--;
                throw failure;
            }
            handled.add(event.name());
            tenants.add(eventTenant.current().orElse(null));
            users.add(currentUser.auditor());
        }
    }

    private static final UUID TENANT = UUID.randomUUID();
    private static final Duration DELAY = Duration.ofSeconds(7);

    private final LocalEventLog log = mock(LocalEventLog.class);
    private final EventTenant eventTenant = new EventTenant();
    private final CurrentUser currentUser = new CurrentUser();
    private final Probe probe = new Probe();
    private final List<Duration> sleeps = new ArrayList<>();
    private final LocalEventBusProperties properties = new LocalEventBusProperties(2, DELAY, Duration.ofSeconds(1));

    private LocalEventConsumer consumer(Sleeper sleeper) throws NoSuchMethodException {
        probe.eventTenant = eventTenant;
        probe.currentUser = currentUser;
        Method method = Probe.class.getMethod("handle", TestEvent.class);
        var subscription = new LocalSubscription("probe#handle(TestEvent)", List.of("topic"), probe, method, TestEvent.class);
        return new LocalEventConsumer(log, JsonMapper.builder().build(), subscription, properties, sleeper, eventTenant,
                currentUser);
    }

    private LocalEventConsumer consumer() throws NoSuchMethodException {
        return consumer(sleeps::add);
    }

    private LoggedEvent event(long id, String name) {
        return event(id, name, null);
    }

    private LoggedEvent event(long id, String name, String user) {
        return new LoggedEvent(id, "topic", UUID.randomUUID(), TENANT, user, "{\"name\":\"" + name + "\"}");
    }

    @Test
    void thatNewEventsShouldResultIntoTheHandlerBeingCalledInOrderAndTheOffsetRemembered() throws Exception {
        // given
        when(log.offset("probe#handle(TestEvent)")).thenReturn(4L);
        when(log.next(List.of("topic"), 4L, 100)).thenReturn(List.of(event(5, "a", "owner-sub"), event(6, "b")));

        // when
        var count = consumer().poll();

        // then
        assertThat(count).isEqualTo(2);
        assertThat(probe.handled).containsExactly("a", "b");
        assertThat(probe.tenants).containsExactly(TENANT, TENANT);
        assertThat(probe.users).containsExactly("owner-sub", CurrentUser.SYSTEM);
        assertThat(eventTenant.current()).isEmpty();
        assertThat(currentUser.id()).isEmpty();
        verify(log).saveOffset("probe#handle(TestEvent)", 5);
        verify(log).saveOffset("probe#handle(TestEvent)", 6);
        assertThat(sleeps).isEmpty();
    }

    @Test
    void thatNoEventsShouldResultIntoNothingHandled() throws Exception {
        // given
        when(log.next(any(), anyLong(), anyInt())).thenReturn(List.of());

        // when / then
        assertThat(consumer().poll()).isZero();
        verify(log, never()).saveOffset(any(), anyLong());
    }

    @Test
    void thatAFailingHandlerShouldResultIntoANewAttemptAfterTheDelay() throws Exception {
        // given
        probe.failuresLeft = 2;
        when(log.next(any(), anyLong(), anyInt())).thenReturn(List.of(event(1, "a")));

        // when
        consumer().poll();

        // then
        assertThat(probe.handled).containsExactly("a");
        assertThat(sleeps).containsExactly(DELAY, DELAY);
        verify(log, never()).deadLetter(any(), any(), any());
        verify(log).saveOffset("probe#handle(TestEvent)", 1);
    }

    @Test
    void thatAnEventThatKeepsFailingShouldResultIntoTheDeadLettersAndTheNextEventBeingHandled() throws Exception {
        // given
        probe.failuresLeft = 3;
        var failing = event(1, "bad");
        when(log.next(any(), anyLong(), anyInt())).thenReturn(List.of(failing, event(2, "good")));

        // when
        consumer().poll();

        // then
        verify(log).deadLetter(org.mockito.ArgumentMatchers.eq("probe#handle(TestEvent)"), org.mockito.ArgumentMatchers.eq(failing), contains("boom"));
        assertThat(probe.handled).containsExactly("good");
        assertThat(sleeps).hasSize(2);
        verify(log, times(2)).saveOffset(any(), anyLong());
    }

    @Test
    void thatAnErrorOfTheHandlerShouldResultIntoTheSameRetryAsAnException() throws Exception {
        // given
        probe.failuresLeft = 1;
        probe.failure = new AssertionError("an error, not an exception");
        when(log.next(any(), anyLong(), anyInt())).thenReturn(List.of(event(1, "a")));

        // when
        consumer().poll();

        // then
        assertThat(probe.handled).containsExactly("a");
        assertThat(sleeps).hasSize(1);
    }

    @Test
    void thatAnUnreadableEventShouldResultIntoTheDeadLetters() throws Exception {
        // given
        var unreadable = new LoggedEvent(1, "topic", UUID.randomUUID(), TENANT, null, "{not json");
        when(log.next(any(), anyLong(), anyInt())).thenReturn(List.of(unreadable));

        // when
        consumer().poll();

        // then
        verify(log).deadLetter(any(), org.mockito.ArgumentMatchers.eq(unreadable), any());
        assertThat(probe.handled).isEmpty();
    }

    @Test
    void thatAnInterruptionWhileWaitingShouldResultIntoNoDeadLetterAndNoOffset() throws Exception {
        // given
        probe.failuresLeft = 1;
        when(log.next(any(), anyLong(), anyInt())).thenReturn(List.of(event(1, "a")));
        Sleeper interrupted = duration -> {
            throw new InterruptedException("stopping");
        };

        // when / then
        assertThatThrownBy(() -> consumer(interrupted).poll()).isInstanceOf(InterruptedException.class);
        verify(log, never()).deadLetter(any(), any(), any());
        verify(log, never()).saveOffset(any(), anyLong());
    }
}
