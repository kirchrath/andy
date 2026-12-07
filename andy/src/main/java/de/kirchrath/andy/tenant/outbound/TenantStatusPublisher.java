package de.kirchrath.andy.tenant.outbound;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.tenant.config.TenantTopicProperties;
import de.kirchrath.andy.tenant.services.TenantStatusChangedEvent;

/** Publishes the status of a tenant for andy-admin once its change is committed. */
@Component
public class TenantStatusPublisher {

    private final EventPublisher eventPublisher;
    private final TenantTopicProperties topics;

    public TenantStatusPublisher(EventPublisher eventPublisher, TenantTopicProperties topics) {
        this.eventPublisher = eventPublisher;
        this.topics = topics;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(TenantStatusChangedEvent event) {
        eventPublisher.publish(topics.tenantStatus(), event.status().id(), event.status());
    }
}
