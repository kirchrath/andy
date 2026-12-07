package de.kirchrath.andy.analysis.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.analysis.services.InputAnalysisApplicationService;
import de.kirchrath.andy.platform.api.TenantContext;

class AnalysisSchedulerTest {

    private final UUID first = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID second = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private final UUID third = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private final TenantContext context = new TenantContext("global");
    private final InputAnalysisApplicationService applicationService = mock(InputAnalysisApplicationService.class);
    private final List<UUID> planned = new ArrayList<>();

    private void recordTenants() {
        org.mockito.Mockito.doAnswer(invocation -> {
            planned.add(context.tenantId().orElseThrow());
            return null;
        }).when(applicationService).plan();
    }

    @Test
    void thatNoTenantsShouldResultIntoNothingPlanned() {
        // given
        var scheduler = new AnalysisScheduler(List::of, context, applicationService);

        // when
        scheduler.plan();

        // then
        verify(applicationService, never()).plan();
    }

    @Test
    void thatTheTenantsShouldTakeTurnsAtTheStartOfEveryRun() {
        // given
        recordTenants();
        var scheduler = new AnalysisScheduler(() -> List.of(first, second, third), context, applicationService);

        // when
        scheduler.plan();
        scheduler.plan();
        scheduler.plan();
        scheduler.plan();

        // then
        assertThat(planned).containsExactly(first, second, third, second, third, first, third, first, second, first,
                second, third);
    }

    @Test
    void thatAFailingTenantShouldNotHoldUpTheOthers() {
        // given
        var calls = new ArrayList<UUID>();
        doThrow(new IllegalStateException("broken")).doAnswer(invocation -> {
            calls.add(context.tenantId().orElseThrow());
            return null;
        }).when(applicationService).plan();
        var scheduler = new AnalysisScheduler(() -> List.of(first, second), context, applicationService);

        // when
        scheduler.plan();

        // then
        assertThat(calls).containsExactly(second);
    }
}
