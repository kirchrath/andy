package de.kirchrath.andy.document.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisContractEventDto;
import de.kirchrath.andy.document.dto.DocumentOwnerTypeDto;
import de.kirchrath.andy.document.services.DocumentApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;

/** The PDF files of the email an contract came from become files of the contract. */
@Component
public class AnalysisContractDocumentEventHandler {

    private final DocumentApplicationService applicationService;

    public AnalysisContractDocumentEventHandler(DocumentApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.analysis-contract}",
            retryTopic = "${app.kafka.topics.analysis-contract-document-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.analysis-contract}")
    public void handle(AnalysisContractEventDto event) {
        applicationService.adoptInputAttachments(event.inputId(), DocumentOwnerTypeDto.CONTRACT, event.id());
    }
}
