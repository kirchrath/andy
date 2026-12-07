package de.kirchrath.andy.platform.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.ActiveTenants;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantAvailability;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.events.ContractHandlers.Received;

/**
 * What every implementation of the event bus must do; the tests of the server edition (Kafka) and of the local edition
 * (database) both run these.
 */
public abstract class EventBusContract {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final UUID TENANT = UUID.randomUUID();
    /** A locked tenant in the register of the tests. */
    public static final UUID LOCKED = UUID.randomUUID();
    /** A tenant the register of the tests does not know (e.g. deleted). */
    public static final UUID UNKNOWN = UUID.randomUUID();

    /** The register of the tests: every tenant is active, except {@link #LOCKED} and {@link #UNKNOWN}. */
    public static ActiveTenants register() {
        return tenantId -> tenantId.equals(LOCKED) ? TenantAvailability.LOCKED
                : tenantId.equals(UNKNOWN) ? TenantAvailability.UNKNOWN : TenantAvailability.ACTIVE;
    }

    protected abstract EventPublisher publisher();

    protected abstract ContractHandlers handlers();

    protected abstract TenantContext context();

    private void publish(String topic, UUID key, String name) {
        publish(TENANT, topic, key, name);
    }

    protected void publish(UUID tenantId, String topic, UUID key, String name) {
        try (var ignored = context().enterTenant(tenantId)) {
            publisher().publish(topic, key, new TestEvent(name));
        }
    }

    @Test
    void thatAPublishedEventShouldResultIntoTheHandlerOfItsTopic() {
        // when
        publish("contract_a", UUID.randomUUID(), "first");

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(handlers().a()).contains("first"));
        assertThat(handlers().b()).doesNotContain("first");
    }

    @Test
    void thatEventsOfDifferentTopicsShouldResultIntoTheirOwnHandlers() {
        // when
        publish("contract_b", UUID.randomUUID(), "for-b");
        publish("contract_a", UUID.randomUUID(), "for-a");

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(handlers().a()).contains("for-a").doesNotContain("for-b");
            assertThat(handlers().b()).contains("for-b").doesNotContain("for-a");
        });
    }

    @Test
    void thatEventsWithTheSameKeyShouldResultIntoTheOrderTheyWerePublishedIn() {
        // given
        var key = UUID.randomUUID();
        var names = IntStream.range(0, 20).mapToObj(index -> "ordered-" + index).toList();

        // when
        names.forEach(name -> publish("contract_b", key, name));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(ordered(handlers().b())).isEqualTo(names));
    }

    @Test
    void thatAnEventOfATenantShouldResultIntoItsHandlerRunningInThatTenant() {
        // when
        publish("contract_a", UUID.randomUUID(), "tenant-event");

        // then
        await().atMost(TIMEOUT).untilAsserted(() ->
                assertThat(handlers().received()).contains(new Received("tenant-event", Optional.of(TENANT))));
    }

    @Test
    void thatAGlobalEventShouldResultIntoTheGlobalHandlerRunningInTheGlobalContext() {
        // when
        context().runGlobal(() -> publisher().publish("contract_global", UUID.randomUUID(), new TestEvent("global-event")));

        // then
        await().atMost(TIMEOUT).untilAsserted(() ->
                assertThat(handlers().received()).contains(new Received("global-event", Optional.empty())));
    }

    @Test
    void thatAnEventWithoutTenantShouldResultIntoNoCallOfAHandlerOfTenantData() {
        // given
        var key = UUID.randomUUID();

        // when
        context().runGlobal(() -> publisher().publish("contract_a", key, new TestEvent("without-tenant")));
        publish("contract_a", key, "after-without-tenant");

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(handlers().a()).contains("after-without-tenant"));
        assertThat(handlers().a()).doesNotContain("without-tenant");
    }

    @Test
    void thatEventsOfALockedOrUnknownTenantShouldResultIntoNoCallOfTheHandler() {
        // given
        var key = UUID.randomUUID();

        // when
        publish(LOCKED, "contract_a", key, "of-locked");
        publish(UNKNOWN, "contract_a", key, "of-unknown");
        publish("contract_a", key, "after-locked-and-unknown");

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(handlers().a()).contains("after-locked-and-unknown"));
        assertThat(handlers().a()).doesNotContain("of-locked", "of-unknown");
    }

    private List<String> ordered(List<String> received) {
        return received.stream().filter(name -> name.startsWith("ordered-")).toList();
    }
}
