package de.kirchrath.andy.invoice.converter;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.invoice.data.entity.LifeArea;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.InvoiceSource;
import de.kirchrath.andy.invoice.data.entity.InvoiceStatus;
import de.kirchrath.andy.invoice.dto.LifeAreaDto;
import de.kirchrath.andy.invoice.dto.InvoiceDto;
import de.kirchrath.andy.invoice.dto.InvoiceEventDto;
import de.kirchrath.andy.invoice.dto.InvoiceListItemDto;
import de.kirchrath.andy.invoice.dto.InvoiceStatusDto;
import de.kirchrath.andy.invoice.dto.InvoiceUpdateDto;
import de.kirchrath.andy.invoice.dto.core.InvoiceEventDataDto;

@Component
public class InvoiceConverter {

    private final InvoiceMapper invoiceMapper;

    public InvoiceConverter(InvoiceMapper invoiceMapper) {
        this.invoiceMapper = invoiceMapper;
    }

    /** A new, unedited and open invoice from an invoice event of andy-core. */
    public Invoice fromCore(de.kirchrath.andy.invoice.dto.core.InvoiceEventDto event, UUID projectId) {
        var origin = event.getOrigin();
        return applyCore(Invoice.builder()
                .source(InvoiceSource.CORE)
                .sourceId(event.getId())
                .originSource(origin == null ? null : invoiceMapper.toEntity(origin.getSource()))
                .originFrom(origin == null ? null : origin.getFrom())
                .originSubject(origin == null ? null : origin.getSubject())
                .area(invoiceMapper.toEntity(event.getArea()))
                .status(InvoiceStatus.OPEN)
                .edited(false)
                .build(), event, projectId);
    }

    /** The data of a newer invoice event of andy-core; status, origin and audit stay. */
    public Invoice applyCore(Invoice invoice, de.kirchrath.andy.invoice.dto.core.InvoiceEventDto event, UUID projectId) {
        InvoiceEventDataDto data = event.getData();
        return invoice.toBuilder()
                .issuer(data.getIssuer())
                .invoiceNumber(data.getInvoiceNumber())
                .amount(data.getAmount())
                .currency(data.getCurrency())
                .description(data.getDescription())
                .dueDate(data.getDueDate())
                .projectId(projectId)
                .build();
    }

    /** The data edited by the user; the invoice counts as edited from now on. */
    public Invoice applyUpdate(Invoice invoice, InvoiceUpdateDto update) {
        return invoice.toBuilder()
                .issuer(update.issuer())
                .invoiceNumber(update.invoiceNumber())
                .amount(update.amount())
                .currency(update.currency().toUpperCase(java.util.Locale.ROOT))
                .description(update.description())
                .dueDate(update.dueDate())
                .projectId(update.projectId())
                .edited(true)
                .build();
    }

    public InvoiceDto toDto(Invoice invoice) {
        return invoiceMapper.toDto(invoice);
    }

    public InvoiceEventDto toEventDto(Invoice invoice) {
        return invoiceMapper.toEventDto(invoice);
    }

    public InvoiceListItemDto toListItemDto(Invoice invoice) {
        return invoiceMapper.toListItemDto(invoice);
    }

    public InvoiceStatus toEntity(InvoiceStatusDto status) {
        return invoiceMapper.toEntity(status);
    }

    /** The given areas, or all areas without any. */
    public Set<LifeArea> toAreas(List<LifeAreaDto> areas) {
        return areas.isEmpty()
                ? Set.of(LifeArea.values())
                : areas.stream().map(invoiceMapper::toEntity).collect(Collectors.toUnmodifiableSet());
    }
}
