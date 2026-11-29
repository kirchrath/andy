package de.kirchrath.andy.core.inbound;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.dto.mail.EmailEventDto;
import de.kirchrath.andy.core.services.InboundEventApplicationService;

/** Emails of andy-mail; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
@Component
public class MailEmailEventHandler {

    private final InboundEventApplicationService inboundEventApplicationService;

    public MailEmailEventHandler(InboundEventApplicationService inboundEventApplicationService) {
        this.inboundEventApplicationService = inboundEventApplicationService;
    }

    @KafkaListener(topics = "${app.kafka.topics.mail-email}")
    public void handle(EmailEventDto event) {
        inboundEventApplicationService.createMailInboundEvent(event);
    }
}
