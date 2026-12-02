package de.kirchrath.andy.contract.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.events.EventHandler;
import de.kirchrath.andy.contract.dto.core.ContractEventDto;
import de.kirchrath.andy.contract.services.CoreContractApplicationService;

/** Contract events of andy-core; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
@Component
public class CoreContractEventHandler {

    private final CoreContractApplicationService coreContractApplicationService;

    public CoreContractEventHandler(CoreContractApplicationService coreContractApplicationService) {
        this.coreContractApplicationService = coreContractApplicationService;
    }

    @EventHandler(topics = "${app.kafka.topics.core-contract}")
    public void handle(ContractEventDto event) {
        coreContractApplicationService.process(event);
    }
}
