package de.kirchrath.andy.invoice.outbound;

import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.invoice.config.WebSocketProperties;
import de.kirchrath.andy.invoice.dto.InvoiceChangedDto;
import de.kirchrath.andy.invoice.services.InvoiceChangedEvent;

/** Sends a signal to connected clients once the change of a invoice is committed. */
@Component
public class InvoiceChangeNotifier {

    private final SimpMessageSendingOperations messagingTemplate;
    private final WebSocketProperties webSocketProperties;

    public InvoiceChangeNotifier(SimpMessageSendingOperations messagingTemplate, WebSocketProperties webSocketProperties) {
        this.messagingTemplate = messagingTemplate;
        this.webSocketProperties = webSocketProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(InvoiceChangedEvent event) {
        messagingTemplate.convertAndSend(webSocketProperties.topics().invoices(), new InvoiceChangedDto(event.invoice().id()));
    }
}
