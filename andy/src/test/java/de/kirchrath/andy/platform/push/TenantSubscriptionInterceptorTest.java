package de.kirchrath.andy.platform.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.security.Principal;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import de.kirchrath.andy.platform.api.TenantAvailability;
import de.kirchrath.andy.platform.api.TenantRole;

class TenantSubscriptionInterceptorTest {

    private static final Principal USER = () -> "testperson";

    private final UUID member = UUID.randomUUID();
    private final UUID inactive = UUID.randomUUID();
    private final Set<UUID> active = Set.of(member);
    private final TenantSubscriptionInterceptor interceptor = new TenantSubscriptionInterceptor(
            new PushProperties("/ws", "/topic/tenants", "/queue/tenants"),
            (principal, tenantId) -> tenantId.equals(member) || tenantId.equals(inactive)
                    ? Optional.of(TenantRole.MEMBER)
                    : Optional.empty(),
            tenantId -> active.contains(tenantId) ? TenantAvailability.ACTIVE : TenantAvailability.LOCKED);
    private final MessageChannel channel = mock(MessageChannel.class);

    private Message<byte[]> frame(StompCommand command, String destination, Principal user) {
        var accessor = StompHeaderAccessor.create(command);
        accessor.setDestination(destination);
        accessor.setUser(user);
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private void assertAllowed(String destination) {
        var message = frame(StompCommand.SUBSCRIBE, destination, USER);
        assertThat(interceptor.preSend(message, channel)).isSameAs(message);
    }

    private void assertRejected(String destination, Principal user) {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, destination, user), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void thatSubscribingToTheTopicsAndQueuesOfAnActiveTenantOfTheUserShouldResultIntoTheSubscription() {
        assertAllowed("/topic/tenants/" + member + "/tasks");
        assertAllowed("/user/queue/tenants/" + member + "/notifications");
        assertAllowed("/topic/tenants/" + member);
    }

    @Test
    void thatSubscribingWithoutAUsableTenantShouldResultIntoARejection() {
        assertRejected("/topic/tenants/" + UUID.randomUUID() + "/tasks", USER);
        assertRejected("/topic/tenants/" + inactive + "/tasks", USER);
        assertRejected("/topic/tenants/not-a-uuid/tasks", USER);
        assertRejected("/topic/tenants", USER);
        assertRejected("/topic/other/" + member, USER);
        assertRejected("/queue/tenants/" + member + "/notifications", USER);
        assertRejected(null, USER);
        assertRejected("/topic/tenants/" + member + "/tasks", null);
    }

    @Test
    void thatSendingFromTheClientShouldResultIntoARejection() {
        assertThatThrownBy(() -> interceptor.preSend(
                frame(StompCommand.SEND, "/topic/tenants/" + member + "/tasks", USER), channel))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void thatOtherFramesShouldResultIntoThemUnchanged() {
        // given
        var connect = frame(StompCommand.CONNECT, null, USER);
        var unsubscribe = frame(StompCommand.UNSUBSCRIBE, null, USER);

        // when / then
        assertThat(interceptor.preSend(connect, channel)).isSameAs(connect);
        assertThat(interceptor.preSend(unsubscribe, channel)).isSameAs(unsubscribe);
    }
}
