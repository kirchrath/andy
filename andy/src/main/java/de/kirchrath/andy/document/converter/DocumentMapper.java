package de.kirchrath.andy.document.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ValueMapping;

import de.kirchrath.andy.document.data.entity.Document;
import de.kirchrath.andy.document.data.entity.DocumentOwnerType;
import de.kirchrath.andy.document.dto.DocumentDto;
import de.kirchrath.andy.document.dto.DocumentOwnerTypeDto;
import de.kirchrath.andy.platform.api.AuditDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface DocumentMapper {

    @Mapping(target = "audit", source = "document")
    DocumentDto toDto(Document document);

    AuditDto toAuditDto(Document document);

    DocumentOwnerType toEntity(DocumentOwnerTypeDto type);

    /** Files that wait for the analysis are not offered. */
    @ValueMapping(source = "INPUT", target = MappingConstants.THROW_EXCEPTION)
    DocumentOwnerTypeDto toDto(DocumentOwnerType type);
}
