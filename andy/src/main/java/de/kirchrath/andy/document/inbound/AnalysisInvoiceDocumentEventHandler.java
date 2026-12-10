package de.kirchrath.andy.document.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisInvoiceEventDto;
import de.kirchrath.andy.document.dto.DocumentOwnerTypeDto;
import de.kirchrath.andy.document.services.DocumentApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;

/** The PDF files of the email an invoice came from become files of the invoice. */
@Component
public class AnalysisInvoiceDocumentEventHandler {

    private final DocumentApplicationService applicationService;

    public AnalysisInvoiceDocumentEventHandler(DocumentApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.analysis-invoice}",
            retryTopic = "${app.kafka.topics.analysis-invoice-document-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.analysis-invoice}")
    public void handle(AnalysisInvoiceEventDto event) {
        applicationService.adoptInputAttachments(event.inputId(), DocumentOwnerTypeDto.INVOICE, event.id());
    }
}
