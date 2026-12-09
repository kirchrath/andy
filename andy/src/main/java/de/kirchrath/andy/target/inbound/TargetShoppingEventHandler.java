package de.kirchrath.andy.target.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.shopping.api.ShoppingItemEventDto;
import de.kirchrath.andy.target.services.TargetSyncApplicationService;

/** The items of the shopping list, to be copied to the targets of the kind SHOPPING of every member. */
@Component
public class TargetShoppingEventHandler {

    private final TargetSyncApplicationService applicationService;

    public TargetShoppingEventHandler(TargetSyncApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.shopping-item}",
            retryTopic = "${app.kafka.topics.target-shopping-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.shopping-item}")
    public void handle(ShoppingItemEventDto event) {
        applicationService.collect(event);
    }
}
