package de.kirchrath.andy.invoice.services;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.invoice.dto.LifeAreaDto;
import de.kirchrath.andy.invoice.dto.InvoiceDto;
import de.kirchrath.andy.invoice.dto.InvoiceListDto;
import de.kirchrath.andy.invoice.dto.InvoiceStatusDto;
import de.kirchrath.andy.invoice.dto.InvoiceUpdateDto;

@Service
public class InvoiceApplicationService {

    private final InvoiceDomainService invoiceDomainService;

    public InvoiceApplicationService(InvoiceDomainService invoiceDomainService) {
        this.invoiceDomainService = invoiceDomainService;
    }

    public InvoiceListDto listInvoices(
            InvoiceStatusDto status, List<LifeAreaDto> areas, UUID project, String tag, Pageable pageable) {
        return invoiceDomainService.listInvoices(status, areas, project, tag, pageable);
    }

    public List<String> listTags(List<LifeAreaDto> areas) {
        return invoiceDomainService.listTags(areas);
    }

    public InvoiceListDto listInvoicesDueInRange(OffsetDateTime from, OffsetDateTime to, List<LifeAreaDto> areas, UUID project) {
        return invoiceDomainService.listInvoicesDueInRange(from, to, areas, project);
    }

    public InvoiceDto getInvoice(UUID id) {
        return invoiceDomainService.getInvoice(id);
    }

    public InvoiceDto updateInvoice(UUID id, InvoiceUpdateDto update) {
        return invoiceDomainService.updateInvoice(id, update);
    }

    public InvoiceDto payInvoice(UUID id) {
        return invoiceDomainService.payInvoice(id);
    }

    public InvoiceDto cancelInvoice(UUID id) {
        return invoiceDomainService.cancelInvoice(id);
    }

    public InvoiceDto reopenInvoice(UUID id) {
        return invoiceDomainService.reopenInvoice(id);
    }
}
