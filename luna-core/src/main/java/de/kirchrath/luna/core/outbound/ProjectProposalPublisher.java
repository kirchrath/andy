package de.kirchrath.luna.core.outbound;

import java.util.UUID;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import de.kirchrath.luna.core.config.TopicProperties;
import de.kirchrath.luna.core.dto.ProjectProposalEventDto;

@Component
public class ProjectProposalPublisher {

    private final KafkaTemplate<UUID, ProjectProposalEventDto> kafkaTemplate;
    private final TopicProperties topicProperties;

    public ProjectProposalPublisher(
            KafkaTemplate<UUID, ProjectProposalEventDto> kafkaTemplate, TopicProperties topicProperties) {
        this.kafkaTemplate = kafkaTemplate;
        this.topicProperties = topicProperties;
    }

    public void publish(ProjectProposalEventDto event) {
        kafkaTemplate.send(topicProperties.projectProposal(), event.id(), event).join();
    }
}
