package de.kirchrath.andy.platform.push;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;

import de.kirchrath.andy.platform.api.ActiveTenants;
import de.kirchrath.andy.platform.tenancy.TenantMemberships;

/**
 * Guards the messages of the clients: a subscription is allowed only to the topics and user queues of an active tenant the
 * user is a member of (from the token of the handshake). Clients send nothing, the signals go one way only.
 */
public class TenantSubscriptionInterceptor implements ChannelInterceptor {

    private final List<Pattern> destinations;
    private final TenantMemberships memberships;
    private final ActiveTenants activeTenants;

    public TenantSubscriptionInterceptor(
            PushProperties properties, TenantMemberships memberships, ActiveTenants activeTenants) {
        this.destinations = List.of(
                tenantDestination(properties.tenantTopics()),
                tenantDestination(PushProperties.USER_PREFIX + properties.userQueues()));
        this.memberships = memberships;
        this.activeTenants = activeTenants;
    }

    private static Pattern tenantDestination(String prefix) {
        return Pattern.compile("^" + Pattern.quote(prefix) + "/([^/]+)(/.*)?$");
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        var accessor = StompHeaderAccessor.wrap(message);
        if (accessor.getCommand() == StompCommand.SEND) {
            throw new MessageDeliveryException(message, "Clients send no messages");
        }
        if (accessor.getCommand() == StompCommand.SUBSCRIBE && !allowed(accessor)) {
            throw new MessageDeliveryException(message, "No subscription to " + accessor.getDestination());
        }
        return message;
    }

    private boolean allowed(StompHeaderAccessor accessor) {
        var user = accessor.getUser();
        return user != null && tenantId(accessor.getDestination())
                .filter(id -> memberships.roleIn(user, id).isPresent() && activeTenants.isActive(id))
                .isPresent();
    }

    private Optional<UUID> tenantId(String destination) {
        if (destination == null) {
            return Optional.empty();
        }
        return destinations.stream()
                .map(pattern -> pattern.matcher(destination))
                .filter(java.util.regex.Matcher::matches)
                .findFirst()
                .flatMap(matched -> uuid(matched.group(1)));
    }

    private Optional<UUID> uuid(String value) {
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
