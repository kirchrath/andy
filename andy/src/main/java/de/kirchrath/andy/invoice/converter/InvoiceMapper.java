package de.kirchrath.andy.invoice.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.invoice.api.InvoiceStatusDto;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.InvoiceStatus;
import de.kirchrath.andy.platform.api.AuditDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface InvoiceMapper {

    AuditDto toAuditDto(Invoice invoice);

    InvoiceStatusDto toDto(InvoiceStatus status);

    InvoiceStatus toEntity(InvoiceStatusDto status);
}
