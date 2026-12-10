package de.kirchrath.andy.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.api.TenantStatusDto;
import de.kirchrath.andy.tenant.api.TenantStatusEventDto;
import de.kirchrath.andy.tenant.data.entity.TenantState;
import de.kirchrath.andy.tenant.data.repository.TenantRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
@TestPropertySource(properties = "app.tenant.migration-location=classpath:db/migration/tenant-failing")
class TenantMigrationFailureIntegrationTest {

    @Autowired
    private TenantApplicationService applicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantRepository repository;

    @MockitoBean
    private EventPublisher eventPublisher;

    @Test
    void thatCreatingATenantWhoseMigrationFailsShouldResultIntoALockedTenantAndFailed() {
        // given
        var id = UUID.randomUUID();

        // when
        global(() -> applicationService.create(id, "Family"));

        // then
        assertThat(global(() -> repository.findById(id)).orElseThrow().status()).isEqualTo(TenantState.LOCKED);
        verify(eventPublisher).publish("andy_tenant_status", id, new TenantStatusEventDto(id, TenantStatusDto.FAILED));
    }

    @Test
    void thatCreatingALockedTenantAgainShouldResultIntoNoStatus() {
        // given
        var id = UUID.randomUUID();
        global(() -> applicationService.create(id, "Family"));
        clearInvocations(eventPublisher);

        // when
        global(() -> applicationService.create(id, "Family"));

        // then
        verify(eventPublisher, never()).publish(anyString(), any(), any());
    }

    private void global(Runnable action) {
        context.runGlobal(action);
    }

    private <T> T global(java.util.function.Supplier<T> action) {
        return context.callGlobal(action);
    }
}
