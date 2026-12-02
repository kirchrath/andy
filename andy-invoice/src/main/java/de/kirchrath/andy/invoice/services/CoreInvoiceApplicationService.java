package de.kirchrath.andy.invoice.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.invoice.dto.core.InvoiceEventDto;

@Service
public class CoreInvoiceApplicationService {

    private final CoreInvoiceDomainService coreInvoiceDomainService;

    public CoreInvoiceApplicationService(CoreInvoiceDomainService coreInvoiceDomainService) {
        this.coreInvoiceDomainService = coreInvoiceDomainService;
    }

    public void process(InvoiceEventDto event) {
        coreInvoiceDomainService.process(event);
    }
}
