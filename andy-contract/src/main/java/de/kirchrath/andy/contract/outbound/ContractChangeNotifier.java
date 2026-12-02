package de.kirchrath.andy.contract.outbound;

import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.contract.config.WebSocketProperties;
import de.kirchrath.andy.contract.dto.ContractChangedDto;
import de.kirchrath.andy.contract.services.ContractChangedEvent;

/** Sends a signal to connected clients once the change of a contract is committed. */
@Component
public class ContractChangeNotifier {

    private final SimpMessageSendingOperations messagingTemplate;
    private final WebSocketProperties webSocketProperties;

    public ContractChangeNotifier(SimpMessageSendingOperations messagingTemplate, WebSocketProperties webSocketProperties) {
        this.messagingTemplate = messagingTemplate;
        this.webSocketProperties = webSocketProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(ContractChangedEvent event) {
        messagingTemplate.convertAndSend(webSocketProperties.topics().contracts(), new ContractChangedDto(event.contract().id()));
    }
}
