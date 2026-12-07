package de.kirchrath.andy.platform.events;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class EventTenantTest {

    private final EventTenant eventTenant = new EventTenant();

    @Test
    void thatSettingATenantShouldResultIntoItUntilCleared() {
        // given
        var tenantId = UUID.randomUUID();

        // when
        eventTenant.set(tenantId);

        // then
        assertThat(eventTenant.current()).contains(tenantId);
        eventTenant.clear();
        assertThat(eventTenant.current()).isEmpty();
    }

    @Test
    void thatSettingNoTenantShouldResultIntoNoneEvenAfterATenant() {
        // given
        eventTenant.set(UUID.randomUUID());

        // when
        eventTenant.set(null);

        // then
        assertThat(eventTenant.current()).isEmpty();
    }
}
