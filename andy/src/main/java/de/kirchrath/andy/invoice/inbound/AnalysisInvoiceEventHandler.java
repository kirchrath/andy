package de.kirchrath.andy.invoice.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.AnalysisInvoiceEventDto;
import de.kirchrath.andy.invoice.services.InvoiceApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;

/** The invoices the analysis found in the inputs of the tenant. */
@Component
public class AnalysisInvoiceEventHandler {

    private final InvoiceApplicationService applicationService;

    public AnalysisInvoiceEventHandler(InvoiceApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.analysis-invoice}",
            retryTopic = "${app.kafka.topics.analysis-invoice-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.analysis-invoice}")
    public void handle(AnalysisInvoiceEventDto event) {
        applicationService.createFromAnalysis(event);
    }
}
