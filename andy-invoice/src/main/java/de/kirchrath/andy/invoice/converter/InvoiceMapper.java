package de.kirchrath.andy.invoice.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.invoice.data.entity.LifeArea;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.OriginSource;
import de.kirchrath.andy.invoice.data.entity.InvoiceStatus;
import de.kirchrath.andy.invoice.dto.AuditDto;
import de.kirchrath.andy.invoice.dto.ElementOriginDto;
import de.kirchrath.andy.invoice.dto.LifeAreaDto;
import de.kirchrath.andy.invoice.dto.InvoiceDataDto;
import de.kirchrath.andy.invoice.dto.InvoiceDto;
import de.kirchrath.andy.invoice.dto.InvoiceEventDto;
import de.kirchrath.andy.invoice.dto.InvoiceListItemDto;
import de.kirchrath.andy.invoice.dto.InvoiceStatusDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface InvoiceMapper {

    @Mapping(target = "origin", source = ".", conditionExpression = "java(invoice.originSource() != null)")
    InvoiceDataDto toDataDto(Invoice invoice);

    AuditDto toAuditDto(Invoice invoice);

    @Mapping(target = "data", source = "invoice")
    @Mapping(target = "audit", source = "invoice")
    InvoiceDto toDto(Invoice invoice);

    @Mapping(target = "audit", source = "invoice")
    @Mapping(target = "data", source = "invoice")
    InvoiceEventDto toEventDto(Invoice invoice);

    InvoiceListItemDto toListItemDto(Invoice invoice);

    InvoiceStatus toEntity(InvoiceStatusDto status);

    LifeArea toEntity(LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.andy.invoice.dto.core.LifeAreaDto area);

    @Mapping(target = "source", source = "originSource")
    @Mapping(target = "from", source = "originFrom")
    @Mapping(target = "subject", source = "originSubject")
    ElementOriginDto toOriginDto(Invoice invoice);

    OriginSource toEntity(de.kirchrath.andy.invoice.dto.core.InboundEventSourceDto source);
}
