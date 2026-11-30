package de.kirchrath.andy.core.outbound;


import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.events.EventPublisher;
import de.kirchrath.andy.core.config.TopicProperties;
import de.kirchrath.andy.core.dto.ProjectProposalEventDto;

@Component
public class ProjectProposalPublisher {

    private final EventPublisher eventPublisher;
    private final TopicProperties topicProperties;

    public ProjectProposalPublisher(
            EventPublisher eventPublisher, TopicProperties topicProperties) {
        this.eventPublisher = eventPublisher;
        this.topicProperties = topicProperties;
    }

    public void publish(ProjectProposalEventDto event) {
        eventPublisher.publish(topicProperties.projectProposal(), event.id(), event);
    }
}
