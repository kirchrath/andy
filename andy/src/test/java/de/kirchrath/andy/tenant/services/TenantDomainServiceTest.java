package de.kirchrath.andy.tenant.services;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.tenant.api.TenantStatusDto;
import de.kirchrath.andy.tenant.api.TenantStatusEventDto;
import de.kirchrath.andy.tenant.data.entity.Tenant;
import de.kirchrath.andy.tenant.data.entity.TenantState;
import de.kirchrath.andy.tenant.data.repository.TenantRepository;

class TenantDomainServiceTest {

    private final TenantRepository repository = mock(TenantRepository.class);
    private final TenantSchemas schemas = mock(TenantSchemas.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final TenantDomainService service = new TenantDomainService(repository, schemas, events,
            mock(TenantEncryption.class));

    @Test
    void thatMigratingActiveTenantsWithAFailingSchemaShouldResultIntoOnlyThatTenantLocked() {
        // given
        var failing = tenant("t_failing");
        var working = tenant("t_working");
        when(repository.findAllByStatus(TenantState.ACTIVE)).thenReturn(List.of(failing, working));
        doThrow(new IllegalStateException("broken")).when(schemas).migrate("t_failing");

        // when
        service.migrateAll();

        // then
        verify(schemas).migrateGlobal();
        verify(repository).save(failing.withStatus(TenantState.LOCKED));
        verify(repository, never()).save(working);
        verify(events).publishEvent(new TenantStatusChangedEvent(
                new TenantStatusEventDto(failing.id(), TenantStatusDto.FAILED)));
        verify(events).publishEvent(new TenantStatusChangedEvent(
                new TenantStatusEventDto(working.id(), TenantStatusDto.READY)));
    }

    private static Tenant tenant(String schemaName) {
        return Tenant.builder().id(UUID.randomUUID()).name(schemaName).status(TenantState.ACTIVE)
                .schemaName(schemaName).version(0L).build();
    }
}
