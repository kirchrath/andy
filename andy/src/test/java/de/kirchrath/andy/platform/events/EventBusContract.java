package de.kirchrath.andy.platform.events;

import de.kirchrath.andy.platform.api.EventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

/**
 * What every implementation of the event bus must do; the tests of the server edition (Kafka) and of the local edition
 * (database) both run these.
 */
public abstract class EventBusContract {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    protected abstract EventPublisher publisher();

    protected abstract ContractHandlers handlers();

    @Test
    void thatAPublishedEventShouldResultIntoTheHandlerOfItsTopic() {
        // when
        publisher().publish("contract_a", UUID.randomUUID(), new TestEvent("first"));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(handlers().a).contains("first"));
        assertThat(handlers().b).doesNotContain("first");
    }

    @Test
    void thatEventsOfDifferentTopicsShouldResultIntoTheirOwnHandlers() {
        // when
        publisher().publish("contract_b", UUID.randomUUID(), new TestEvent("for-b"));
        publisher().publish("contract_a", UUID.randomUUID(), new TestEvent("for-a"));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(handlers().a).contains("for-a").doesNotContain("for-b");
            assertThat(handlers().b).contains("for-b").doesNotContain("for-a");
        });
    }

    @Test
    void thatEventsWithTheSameKeyShouldResultIntoTheOrderTheyWerePublishedIn() {
        // given
        var key = UUID.randomUUID();
        var names = IntStream.range(0, 20).mapToObj(index -> "ordered-" + index).toList();

        // when
        names.forEach(name -> publisher().publish("contract_b", key, new TestEvent(name)));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(ordered(handlers().b)).isEqualTo(names));
    }

    private List<String> ordered(List<String> received) {
        return received.stream().filter(name -> name.startsWith("ordered-")).toList();
    }
}
