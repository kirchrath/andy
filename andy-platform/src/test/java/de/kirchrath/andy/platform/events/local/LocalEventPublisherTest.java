package de.kirchrath.andy.platform.events.local;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.events.TestEvent;
import tools.jackson.databind.json.JsonMapper;

class LocalEventPublisherTest {

    private final LocalEventLog log = mock(LocalEventLog.class);

    @Test
    void thatPublishingAnEventShouldResultIntoItsJsonInTheLogAndTheHandlersWoken() {
        // given
        var woken = new AtomicInteger();
        var publisher = new LocalEventPublisher(log, JsonMapper.builder().build(), woken::incrementAndGet);
        var key = UUID.randomUUID();

        // when
        publisher.publish("andy_task_task", key, new TestEvent("one"));

        // then
        verify(log).append(eq("andy_task_task"), eq(key), eq("{\"name\":\"one\"}"));
        org.assertj.core.api.Assertions.assertThat(woken).hasValue(1);
    }
}
