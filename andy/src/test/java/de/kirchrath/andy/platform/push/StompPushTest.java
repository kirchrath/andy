package de.kirchrath.andy.platform.push;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessageSendingOperations;

import de.kirchrath.andy.platform.api.NoTenantContextException;
import de.kirchrath.andy.platform.api.TenantContext;

class StompPushTest {

    private final SimpMessageSendingOperations messaging = mock(SimpMessageSendingOperations.class);
    private final TenantContext context = new TenantContext("andy");
    private final StompPush push =
            new StompPush(messaging, context, new PushProperties("/ws", "/topic/tenants", "/queue/tenants"));
    private final UUID tenantId = UUID.randomUUID();
    private final Object signal = new Object();

    @Test
    void thatASignalForTheTenantShouldResultIntoItOnTheTopicOfTheTenant() {
        // when
        try (var ignored = context.enterTenant(tenantId)) {
            push.toTenant("tasks", signal);
        }

        // then
        verify(messaging).convertAndSend("/topic/tenants/" + tenantId + "/tasks", signal);
    }

    @Test
    void thatASignalForAUserShouldResultIntoItInTheQueueOfTheUserForTheTenant() {
        // when
        try (var ignored = context.enterTenant(tenantId)) {
            push.toUser("someone", "notifications", signal);
        }

        // then
        verify(messaging).convertAndSendToUser("someone", "/queue/tenants/" + tenantId + "/notifications", signal);
    }

    @Test
    void thatASignalWithoutTenantShouldResultIntoAnErrorAndNothingSent() {
        // when / then
        assertThatThrownBy(() -> push.toTenant("tasks", signal)).isInstanceOf(NoTenantContextException.class);
        context.runGlobal(() -> assertThatThrownBy(() -> push.toUser("someone", "notifications", signal))
                .isInstanceOf(NoTenantContextException.class));
        verifyNoInteractions(messaging);
    }
}
