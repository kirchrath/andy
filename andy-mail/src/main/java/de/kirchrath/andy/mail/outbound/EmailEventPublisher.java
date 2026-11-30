package de.kirchrath.andy.mail.outbound;


import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.mail.config.TopicProperties;
import de.kirchrath.andy.mail.dto.EmailEventDto;
import de.kirchrath.andy.mail.services.EmailSavedEvent;
import lombok.extern.slf4j.Slf4j;

/** Publishes a fetched email on its topic once it is committed. */
@Slf4j
@Component
public class EmailEventPublisher {

    private final EventPublisher eventPublisher;
    private final TopicProperties topicProperties;

    public EmailEventPublisher(EventPublisher eventPublisher, TopicProperties topicProperties) {
        this.eventPublisher = eventPublisher;
        this.topicProperties = topicProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(EmailSavedEvent event) {
        var email = event.email();
        eventPublisher.publish(topicProperties.email(), email.id(), email);
        log.debug("Published email {} of account {}", email.id(), email.data().account());
    }
}
