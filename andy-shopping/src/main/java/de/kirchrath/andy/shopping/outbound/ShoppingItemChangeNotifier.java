package de.kirchrath.andy.shopping.outbound;

import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import de.kirchrath.andy.shopping.config.WebSocketProperties;
import de.kirchrath.andy.shopping.dto.ShoppingItemChangedDto;
import de.kirchrath.andy.shopping.services.ShoppingItemChangedEvent;

/** Sends a signal to connected clients once the change of a shoppingItem is committed. */
@Component
public class ShoppingItemChangeNotifier {

    private final SimpMessageSendingOperations messagingTemplate;
    private final WebSocketProperties webSocketProperties;

    public ShoppingItemChangeNotifier(SimpMessageSendingOperations messagingTemplate, WebSocketProperties webSocketProperties) {
        this.messagingTemplate = messagingTemplate;
        this.webSocketProperties = webSocketProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyChanged(ShoppingItemChangedEvent event) {
        messagingTemplate.convertAndSend(webSocketProperties.topics().shoppingItems(), new ShoppingItemChangedDto(event.shoppingItem().id()));
    }
}
