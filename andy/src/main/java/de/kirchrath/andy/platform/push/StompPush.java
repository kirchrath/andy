package de.kirchrath.andy.platform.push;

import org.springframework.messaging.simp.SimpMessageSendingOperations;

import de.kirchrath.andy.platform.api.NoTenantContextException;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;

/** Sends the signals with STOMP to the topics and user queues of the tenant of the current context. */
public class StompPush implements Push {

    private final SimpMessageSendingOperations messaging;
    private final TenantContext context;
    private final PushProperties properties;

    public StompPush(SimpMessageSendingOperations messaging, TenantContext context, PushProperties properties) {
        this.messaging = messaging;
        this.context = context;
        this.properties = properties;
    }

    @Override
    public void toTenant(String path, Object signal) {
        messaging.convertAndSend(properties.tenantTopics() + "/" + tenantId() + "/" + path, signal);
    }

    @Override
    public void toUser(String user, String path, Object signal) {
        messaging.convertAndSendToUser(user, properties.userQueues() + "/" + tenantId() + "/" + path, signal);
    }

    private String tenantId() {
        return context.tenantId().orElseThrow(NoTenantContextException::new).toString();
    }
}
