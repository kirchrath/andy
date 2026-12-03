package de.kirchrath.andy.invoice.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.events.EventHandler;
import de.kirchrath.andy.invoice.dto.core.InvoiceEventDto;
import de.kirchrath.andy.invoice.services.CoreInvoiceApplicationService;

/** Invoice events of andy-core; failures are retried via the retry topic and end up in the DLT (see KafkaConfig). */
@Component
public class CoreInvoiceEventHandler {

    private final CoreInvoiceApplicationService coreInvoiceApplicationService;

    public CoreInvoiceEventHandler(CoreInvoiceApplicationService coreInvoiceApplicationService) {
        this.coreInvoiceApplicationService = coreInvoiceApplicationService;
    }

    @EventHandler(topics = "${app.kafka.topics.core-invoice}")
    public void handle(InvoiceEventDto event) {
        coreInvoiceApplicationService.process(event);
    }
}
