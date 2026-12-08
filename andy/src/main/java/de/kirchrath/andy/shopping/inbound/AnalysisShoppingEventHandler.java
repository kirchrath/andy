package de.kirchrath.andy.shopping.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisShoppingEventDto;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.shopping.services.ShoppingApplicationService;

/** The instructions for the shopping list the analysis found in the inputs of the tenant. */
@Component
public class AnalysisShoppingEventHandler {

    private final ShoppingApplicationService applicationService;

    public AnalysisShoppingEventHandler(ShoppingApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.analysis-shopping}",
            retryTopic = "${app.kafka.topics.analysis-shopping-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.analysis-shopping}")
    public void handle(AnalysisShoppingEventDto event) {
        applicationService.applyFromAnalysis(event);
    }
}
