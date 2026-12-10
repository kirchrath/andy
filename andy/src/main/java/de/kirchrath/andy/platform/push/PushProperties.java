package de.kirchrath.andy.platform.push;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param endpoint     the WebSocket endpoint ({@code app.websocket.endpoint}); without it there is no push
 * @param tenantTopics the prefix of the topics of the tenants ({@code app.websocket.tenant-topics})
 * @param userQueues   the prefix of the queues of a user per tenant ({@code app.websocket.user-queues}), under the user
 *                     prefix {@code /user}
 */
@ConfigurationProperties("app.websocket")
public record PushProperties(
        String endpoint,
        @DefaultValue("/topic/tenants") String tenantTopics,
        @DefaultValue("/queue/tenants") String userQueues) {

    public static final String USER_PREFIX = "/user";
}
