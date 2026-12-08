package de.kirchrath.andy.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.contract.inbound.ContractScheduler;
import de.kirchrath.andy.contract.services.ContractApplicationService;
import de.kirchrath.andy.platform.api.TenantContext;

class ContractSchedulerTest {

    private final UUID first = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID second = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private final TenantContext context = new TenantContext("global");
    private final ContractApplicationService applicationService = mock(ContractApplicationService.class);

    @Test
    void thatNoTenantsShouldResultIntoNothingRefreshedAndAFailingTenantShouldNotHoldUpTheOthers() {
        // given
        new ContractScheduler(List::of, context, applicationService).refresh();
        var refreshed = new ArrayList<UUID>();
        doThrow(new IllegalStateException("broken")).doAnswer(invocation -> {
            refreshed.add(context.tenantId().orElseThrow());
            return null;
        }).when(applicationService).refreshTasks();

        // when
        new ContractScheduler(() -> List.of(first, second), context, applicationService).refresh();

        // then
        assertThat(refreshed).containsExactly(second);
    }
}
