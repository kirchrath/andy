package de.kirchrath.andy.document.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.document.dto.DocumentOwnerTypeDto;
import de.kirchrath.andy.document.services.DocumentApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;

/** The files of a contract that was removed go with it. */
@Component
public class ContractDocumentEventHandler {

    private final DocumentApplicationService applicationService;

    public ContractDocumentEventHandler(DocumentApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.contract-contract}",
            retryTopic = "${app.kafka.topics.contract-contract-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.contract-contract}")
    public void handle(ContractEventDto event) {
        if (event.data().deleted()) {
            applicationService.deleteDocumentsOf(DocumentOwnerTypeDto.CONTRACT, event.id());
        }
    }
}
