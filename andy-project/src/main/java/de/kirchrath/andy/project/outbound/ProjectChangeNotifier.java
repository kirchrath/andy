package de.kirchrath.andy.project.outbound;

import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.project.config.WebSocketProperties;
import de.kirchrath.andy.project.dto.ProjectChangedDto;
import de.kirchrath.andy.project.services.ProjectChangedEvent;

/** Sends a signal to connected clients once the change of a project is committed. */
@Component
public class ProjectChangeNotifier {

    private final SimpMessageSendingOperations messagingTemplate;
    private final WebSocketProperties webSocketProperties;

    public ProjectChangeNotifier(SimpMessageSendingOperations messagingTemplate, WebSocketProperties webSocketProperties) {
        this.messagingTemplate = messagingTemplate;
        this.webSocketProperties = webSocketProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(ProjectChangedEvent event) {
        messagingTemplate.convertAndSend(webSocketProperties.topics().projects(), new ProjectChangedDto(event.project().id()));
    }
}
