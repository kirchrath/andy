package de.kirchrath.andy.source.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.platform.api.AuditDto;
import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.data.entity.SourceType;
import de.kirchrath.andy.source.dto.SourceDto;
import de.kirchrath.andy.source.dto.SourceTypeDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface SourceMapper {

    @Mapping(target = "passwordSet", expression = "java(source.password() != null)")
    @Mapping(target = "audit", source = "source")
    SourceDto toDto(Source source, long skippedMails);

    AuditDto toAuditDto(Source source);

    SourceType toEntity(SourceTypeDto type);
}
