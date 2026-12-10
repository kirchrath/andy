package de.kirchrath.andy.source.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.source.services.SourcePollApplicationService;
import de.kirchrath.andy.platform.api.TenantContext;

class SourceSchedulerTest {

    private final UUID first = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID second = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private final UUID third = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private final TenantContext context = new TenantContext("global");
    private final SourcePollApplicationService applicationService = mock(SourcePollApplicationService.class);
    private final List<UUID> polled = new ArrayList<>();

    private void recordTenants() {
        org.mockito.Mockito.doAnswer(invocation -> {
            polled.add(context.tenantId().orElseThrow());
            return null;
        }).when(applicationService).poll();
    }

    @Test
    void thatNoTenantsShouldResultIntoNothingRead() {
        // given
        var scheduler = new SourceScheduler(List::of, context, applicationService);

        // when
        scheduler.poll();

        // then
        verify(applicationService, never()).poll();
    }

    @Test
    void thatTheTenantsShouldTakeTurnsAtTheStartOfEveryRun() {
        // given
        recordTenants();
        var scheduler = new SourceScheduler(() -> List.of(first, second, third), context, applicationService);

        // when
        scheduler.poll();
        scheduler.poll();
        scheduler.poll();
        scheduler.poll();

        // then
        assertThat(polled).containsExactly(first, second, third, second, third, first, third, first, second, first,
                second, third);
    }

    @Test
    void thatAFailingTenantShouldNotHoldUpTheOthers() {
        // given
        var calls = new ArrayList<UUID>();
        doThrow(new IllegalStateException("broken")).doAnswer(invocation -> {
            calls.add(context.tenantId().orElseThrow());
            return null;
        }).when(applicationService).poll();
        var scheduler = new SourceScheduler(() -> List.of(first, second), context, applicationService);

        // when
        scheduler.poll();

        // then
        assertThat(calls).containsExactly(second);
    }
}
