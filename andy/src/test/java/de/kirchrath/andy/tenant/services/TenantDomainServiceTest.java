package de.kirchrath.andy.tenant.services;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.tenant.api.TenantStatusDto;
import de.kirchrath.andy.tenant.api.TenantStatusEventDto;
import de.kirchrath.andy.tenant.data.entity.Tenant;
import de.kirchrath.andy.tenant.data.entity.TenantState;
import de.kirchrath.andy.tenant.data.repository.TenantRepository;
import de.kirchrath.andy.tenant.exception.LastTenantException;
import de.kirchrath.andy.tenant.exception.TenantNotFoundException;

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

    @Test
    void thatRenamingATenantShouldResultIntoTheNewNameSaved() {
        // given
        var tenant = tenant("t_a");
        when(repository.findById(tenant.id())).thenReturn(Optional.of(tenant));

        // when
        service.rename(tenant.id(), "New");

        // then
        verify(repository).save(tenant.toBuilder().name("New").build());
    }

    @Test
    void thatRenamingAnUnknownTenantShouldResultIntoNotFound() {
        // given
        var id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> service.rename(id, "New")).isInstanceOf(TenantNotFoundException.class);
    }

    @Test
    void thatDeletingAnotherTenantShouldResultIntoItsSchemaDropped() {
        // given
        var tenant = tenant("t_a");
        when(repository.existsById(tenant.id())).thenReturn(true);
        when(repository.count()).thenReturn(2L);
        when(repository.findById(tenant.id())).thenReturn(Optional.of(tenant));

        // when
        service.deleteUnlessLast(tenant.id());

        // then
        verify(schemas).drop("t_a");
        verify(repository).delete(tenant);
    }

    @Test
    void thatDeletingTheLastTenantShouldBeRefused() {
        // given
        var tenant = tenant("t_a");
        when(repository.existsById(tenant.id())).thenReturn(true);
        when(repository.count()).thenReturn(1L);

        // when / then
        assertThatThrownBy(() -> service.deleteUnlessLast(tenant.id())).isInstanceOf(LastTenantException.class);
        verify(schemas, never()).drop("t_a");
    }

    @Test
    void thatDeletingAnUnknownTenantShouldResultIntoNotFound() {
        // given
        var id = UUID.randomUUID();
        when(repository.existsById(id)).thenReturn(false);

        // when / then
        assertThatThrownBy(() -> service.deleteUnlessLast(id)).isInstanceOf(TenantNotFoundException.class);
    }

    private static Tenant tenant(String schemaName) {
        return Tenant.builder().id(UUID.randomUUID()).name(schemaName).status(TenantState.ACTIVE)
                .schemaName(schemaName).version(0L).build();
    }
}
