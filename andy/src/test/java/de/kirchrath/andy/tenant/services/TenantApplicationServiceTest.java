package de.kirchrath.andy.tenant.services;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class TenantApplicationServiceTest {

    private final TenantDomainService domainService = mock(TenantDomainService.class);
    private final TenantApplicationService service = new TenantApplicationService(domainService);

    @Test
    void thatCreatingALocalTenantShouldResultIntoItCreatedInTheDomain() {
        // given
        var id = UUID.randomUUID();

        // when
        service.createLocal(id, "Work");

        // then
        verify(domainService).create(id, "Work");
    }

    @Test
    void thatRenamingShouldResultIntoTheDomainRenaming() {
        // given
        var id = UUID.randomUUID();

        // when
        service.rename(id, "Home");

        // then
        verify(domainService).rename(id, "Home");
    }

    @Test
    void thatDeletingShouldResultIntoTheGuardedDeletionInTheDomain() {
        // given
        var id = UUID.randomUUID();

        // when
        service.deleteUnlessLast(id);

        // then
        verify(domainService).deleteUnlessLast(id);
    }
}
