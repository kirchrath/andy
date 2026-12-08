package de.kirchrath.andy.invoice.converter;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.invoice.api.InvoiceDataDto;
import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.invoice.config.InvoiceProperties;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.InvoiceStatus;
import de.kirchrath.andy.invoice.dto.InvoiceContentDto;
import de.kirchrath.andy.invoice.dto.InvoiceDto;
import de.kirchrath.andy.platform.api.ElementTaskEventDto;

@Component
public class InvoiceConverter {

    private final InvoiceMapper mapper;
    private final InvoiceProperties properties;

    public InvoiceConverter(InvoiceMapper mapper, InvoiceProperties properties) {
        this.mapper = mapper;
        this.properties = properties;
    }

    /** An open invoice a member entered; the task to pay belongs to the member. */
    public Invoice toNewInvoice(InvoiceContentDto content, String triggeredBy) {
        return apply(Invoice.builder().id(UUID.randomUUID()).status(InvoiceStatus.OPEN).triggeredBy(triggeredBy).build(), content)
                .toBuilder().edited(false).build();
    }

    /** The content of an invoice replaced by what a member entered; the invoice counts as edited from now on. */
    public Invoice apply(Invoice invoice, InvoiceContentDto content) {
        return invoice.toBuilder()
                .sender(content.sender().strip())
                .invoiceNumber(content.invoiceNumber())
                .amount(content.amount())
                .currency(content.currency())
                .invoiceDate(content.invoiceDate())
                .dueDate(content.dueDate())
                .contractId(content.contractId())
                .edited(true)
                .build();
    }

    public InvoiceDto toDto(Invoice invoice) {
        var event = toEventDto(invoice);
        return new InvoiceDto(event.id(), event.data(), event.audit());
    }

    public InvoiceEventDto toEventDto(Invoice invoice) {
        return new InvoiceEventDto(invoice.id(), mapper.toAuditDto(invoice), toDataDto(invoice, false));
    }

    /** The last event of an invoice that is removed. */
    public InvoiceEventDto toDeletedEventDto(Invoice invoice) {
        return new InvoiceEventDto(invoice.id(), mapper.toAuditDto(invoice), toDataDto(invoice, true));
    }

    private InvoiceDataDto toDataDto(Invoice invoice, boolean deleted) {
        return new InvoiceDataDto(invoice.sender(), invoice.invoiceNumber(), invoice.amount(), invoice.currency(),
                invoice.invoiceDate(), invoice.dueDate(), invoice.contractId(), mapper.toDto(invoice.status()), invoice.paidDate(),
                invoice.edited(), deleted);
    }

    /** The id of the one task that belongs to an invoice. */
    public static UUID taskIdOf(UUID invoiceId) {
        return UUID.nameUUIDFromBytes(("invoice-payment:" + invoiceId).getBytes(StandardCharsets.UTF_8));
    }

    /** The task to pay the invoice, due on its due date; closed if the invoice is paid, cancelled or removed. */
    public ElementTaskEventDto toTaskEvent(Invoice invoice, boolean removed) {
        var closed = removed || invoice.status() != InvoiceStatus.OPEN;
        return new ElementTaskEventDto(taskIdOf(invoice.id()), invoice.id(), invoice.triggeredBy(),
                properties.taskTitle().formatted(invoice.sender()),
                invoice.amount() == null ? null
                        : properties.taskDescription().formatted(invoice.amount().toPlainString()
                                + (invoice.currency() == null ? "" : " " + invoice.currency())),
                invoice.dueDate() == null ? null : invoice.dueDate().atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime(), closed);
    }
}
