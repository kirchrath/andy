package de.kirchrath.andy.invoice.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.invoice.services.InvoiceApplicationService;
import de.kirchrath.andy.platform.api.EventHandler;

/** The invoices of a contract that was removed lose it. */
@Component
public class ContractInvoiceEventHandler {

    private final InvoiceApplicationService applicationService;

    public ContractInvoiceEventHandler(InvoiceApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @EventHandler(
            topics = "${app.kafka.topics.contract-contract}",
            retryTopic = "${app.kafka.topics.contract-contract-invoice-retry}",
            properties = "spring.json.value.default.type=${app.kafka.value-types.contract-contract}")
    public void handle(ContractEventDto event) {
        if (event.data().deleted()) {
            applicationService.removeContract(event.id());
        }
    }
}
