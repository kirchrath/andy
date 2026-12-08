package de.kirchrath.andy.invoice.inbound;

import java.util.List;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.invoice.api.InvoiceEventSource;
import de.kirchrath.andy.invoice.services.InvoiceApplicationService;

@Component
public class InvoiceEventSourceProvider implements InvoiceEventSource {

    private final InvoiceApplicationService applicationService;

    public InvoiceEventSourceProvider(InvoiceApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public List<InvoiceEventDto> events() {
        return applicationService.events();
    }
}
