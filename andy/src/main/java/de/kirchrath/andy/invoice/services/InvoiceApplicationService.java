package de.kirchrath.andy.invoice.services;

import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.analysis.api.AnalysisInvoiceEventDto;
import de.kirchrath.andy.invoice.api.InvoiceStatusDto;
import de.kirchrath.andy.invoice.dto.InvoiceContentDto;
import de.kirchrath.andy.invoice.dto.InvoiceDto;
import de.kirchrath.andy.invoice.dto.InvoiceListDto;
import de.kirchrath.andy.invoice.dto.InvoiceUpdateDto;
import de.kirchrath.andy.task.api.TaskStatusDto;

@Service
public class InvoiceApplicationService {

    private final InvoiceDomainService domainService;

    public InvoiceApplicationService(InvoiceDomainService domainService) {
        this.domainService = domainService;
    }

    public InvoiceListDto listInvoices(InvoiceStatusDto status, UUID contractId) {
        return domainService.listInvoices(status, contractId);
    }

    public InvoiceDto getInvoice(UUID id) {
        return domainService.getInvoice(id);
    }

    public InvoiceDto createInvoice(InvoiceContentDto content) {
        return domainService.createInvoice(content);
    }

    public void createFromAnalysis(AnalysisInvoiceEventDto event) {
        domainService.createFromAnalysis(event);
    }

    public InvoiceDto updateInvoice(UUID id, InvoiceUpdateDto update) {
        return domainService.updateInvoice(id, update);
    }

    public InvoiceDto payInvoice(UUID id) {
        return domainService.payInvoice(id);
    }

    public InvoiceDto reopenInvoice(UUID id) {
        return domainService.reopenInvoice(id);
    }

    public InvoiceDto cancelInvoice(UUID id) {
        return domainService.cancelInvoice(id);
    }

    public void deleteInvoice(UUID id) {
        domainService.deleteInvoice(id);
    }

    public void applyTaskStatus(UUID invoiceId, TaskStatusDto status) {
        domainService.applyTaskStatus(invoiceId, status);
    }

    public void removeContract(UUID contractId) {
        domainService.removeContract(contractId);
    }

    public List<InvoiceEventDto> events() {
        return domainService.events();
    }
}
