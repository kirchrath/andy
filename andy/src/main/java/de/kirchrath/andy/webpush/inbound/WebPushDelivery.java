package de.kirchrath.andy.webpush.inbound;

import java.util.ArrayList;
import java.util.concurrent.Executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.NotificationDelivery;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.webpush.dto.WebPushPayloadDto;
import de.kirchrath.andy.webpush.outbound.WebPushSender;
import de.kirchrath.andy.webpush.services.WebPushApplicationService;
import tools.jackson.databind.json.JsonMapper;

/** Sends a new notification to the browsers of its recipient, off the thread of the change and outside of any transaction. */
@Component
@ServerEdition
public class WebPushDelivery implements NotificationDelivery {

    private static final Logger LOGGER = LoggerFactory.getLogger(WebPushDelivery.class);

    private final WebPushApplicationService service;
    private final WebPushSender sender;
    private final TenantContext context;
    private final JsonMapper jsonMapper;
    private final Executor executor;

    public WebPushDelivery(WebPushApplicationService service, WebPushSender sender, TenantContext context, JsonMapper jsonMapper,
            WebPushExecutor executor) {
        this.service = service;
        this.sender = sender;
        this.context = context;
        this.jsonMapper = jsonMapper;
        this.executor = executor.executor();
    }

    @Override
    public void deliver(String recipient, NotificationKind kind, String text) {
        var tenantId = context.current().orElseThrow();
        var payload = jsonMapper.writeValueAsString(new WebPushPayloadDto(kind, text));
        executor.execute(() -> {
            try {
                context.runInTenant(tenantId, () -> send(recipient, payload));
            } catch (RuntimeException e) {
                LOGGER.warn("A Web Push message could not be sent: {}", e.toString());
            }
        });
    }

    private void send(String recipient, String payload) {
        var batch = service.batch(recipient);
        if (batch == null) {
            return;
        }
        var gone = new ArrayList<String>();
        for (var subscription : batch.subscriptions()) {
            if (sender.send(batch.publicKey(), batch.privateKey(), subscription, payload) == WebPushSender.Result.GONE) {
                gone.add(subscription.endpoint());
            }
        }
        if (!gone.isEmpty()) {
            service.remove(gone);
        }
    }
}
