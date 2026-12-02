package de.kirchrath.andy.shopping.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.events.EventHandler;
import de.kirchrath.andy.shopping.dto.core.ShoppingItemEventDto;
import de.kirchrath.andy.shopping.services.CoreShoppingItemApplicationService;

/** ShoppingItem events of andy-core; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
@Component
public class CoreShoppingItemEventHandler {

    private final CoreShoppingItemApplicationService coreShoppingItemApplicationService;

    public CoreShoppingItemEventHandler(CoreShoppingItemApplicationService coreShoppingItemApplicationService) {
        this.coreShoppingItemApplicationService = coreShoppingItemApplicationService;
    }

    @EventHandler(topics = "${app.kafka.topics.core-shopping-item}")
    public void handle(ShoppingItemEventDto event) {
        coreShoppingItemApplicationService.process(event);
    }
}
