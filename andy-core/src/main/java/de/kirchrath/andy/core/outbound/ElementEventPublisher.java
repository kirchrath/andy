package de.kirchrath.andy.core.outbound;


import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.core.dto.ElementEventDto;

@Component
public class ElementEventPublisher {

    private final EventPublisher eventPublisher;

    public ElementEventPublisher(EventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public void publish(String topic, ElementEventDto event) {
        eventPublisher.publish(topic, event.id(), event);
    }
}
