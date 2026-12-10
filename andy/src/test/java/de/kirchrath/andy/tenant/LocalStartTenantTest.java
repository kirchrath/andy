package de.kirchrath.andy.tenant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.tenant.inbound.LocalStartTenant;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

class LocalStartTenantTest {

    private final TenantApplicationService service = mock(TenantApplicationService.class);
    private final LocalStartTenant startTenant = new LocalStartTenant(service);

    @Test
    void thatAnEmptyRegisterShouldResultIntoTheTenantPersoenlich() {
        // given
        when(service.count()).thenReturn(0L);

        // when
        startTenant.ensure();

        // then
        verify(service).createLocal(any(UUID.class), eq("Persönlich"));
    }

    @Test
    void thatARegisterWithATenantShouldResultIntoNoNewTenant() {
        // given
        when(service.count()).thenReturn(1L);

        // when
        startTenant.ensure();

        // then
        verify(service, never()).createLocal(any(), any());
    }
}
