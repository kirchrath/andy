package de.kirchrath.andy.project.outbound;

import java.util.UUID;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.project.config.TopicProperties;
import de.kirchrath.andy.project.dto.ProjectEventDto;
import de.kirchrath.andy.project.services.ProjectChangedEvent;
import lombok.extern.slf4j.Slf4j;

/** Publishes the full state of a project on Kafka once its change is committed. */
@Slf4j
@Component
public class ProjectEventPublisher {

    private final KafkaTemplate<UUID, ProjectEventDto> kafkaTemplate;
    private final TopicProperties topicProperties;

    public ProjectEventPublisher(KafkaTemplate<UUID, ProjectEventDto> kafkaTemplate, TopicProperties topicProperties) {
        this.kafkaTemplate = kafkaTemplate;
        this.topicProperties = topicProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(ProjectChangedEvent event) {
        var project = event.project();
        kafkaTemplate.send(topicProperties.project(), project.id(), project).join();
        log.debug("Published project {} in version {}", project.id(), project.audit().version());
    }
}
