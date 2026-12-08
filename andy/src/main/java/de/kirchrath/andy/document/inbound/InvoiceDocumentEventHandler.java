package de.kirchrath.andy.document.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.document.dto.DocumentOwnerTypeDto;
import de.kirchrath.andy.document.services.DocumentApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;

/** The files of an invoice that was removed go with it. */
@Component
public class InvoiceDocumentEventHandler {

    private final DocumentApplicationService applicationService;

    public InvoiceDocumentEventHandler(DocumentApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.invoice-invoice}",
            retryTopic = "${app.kafka.topics.invoice-invoice-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.invoice-invoice}")
    public void handle(InvoiceEventDto event) {
        if (event.data().deleted()) {
            applicationService.deleteDocumentsOf(DocumentOwnerTypeDto.INVOICE, event.id());
        }
    }
}
