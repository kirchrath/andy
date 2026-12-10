package de.kirchrath.andy.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.document.inbound.DocumentScheduler;
import de.kirchrath.andy.document.services.DocumentApplicationService;
import de.kirchrath.andy.platform.api.TenantContext;

class DocumentSchedulerTest {

    private final UUID first = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID second = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private final TenantContext context = new TenantContext("global");
    private final DocumentApplicationService applicationService = mock(DocumentApplicationService.class);

    @Test
    void thatNoTenantsShouldResultIntoNothingRemovedAndAFailingTenantShouldNotHoldUpTheOthers() {
        // given
        new DocumentScheduler(List::of, context, applicationService).clean();
        var cleaned = new ArrayList<UUID>();
        doThrow(new IllegalStateException("broken")).doAnswer(invocation -> {
            cleaned.add(context.tenantId().orElseThrow());
            return null;
        }).when(applicationService).removeExpiredInputAttachments();

        // when
        new DocumentScheduler(() -> List.of(first, second), context, applicationService).clean();

        // then
        assertThat(cleaned).containsExactly(second);
    }
}
