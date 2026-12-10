package de.kirchrath.andy.contract.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisContractEventDto;
import de.kirchrath.andy.contract.services.ContractApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;

/** The contracts the analysis found in the inputs of the tenant. */
@Component
public class AnalysisContractEventHandler {

    private final ContractApplicationService applicationService;

    public AnalysisContractEventHandler(ContractApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.analysis-contract}",
            retryTopic = "${app.kafka.topics.analysis-contract-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.analysis-contract}")
    public void handle(AnalysisContractEventDto event) {
        applicationService.createFromAnalysis(event);
    }
}
