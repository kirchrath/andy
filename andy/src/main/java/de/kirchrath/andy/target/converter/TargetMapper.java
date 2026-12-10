package de.kirchrath.andy.target.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.platform.api.AuditDto;
import de.kirchrath.andy.target.data.entity.Target;
import de.kirchrath.andy.target.data.entity.TargetKind;
import de.kirchrath.andy.target.data.entity.TargetType;
import de.kirchrath.andy.target.dto.TargetDto;
import de.kirchrath.andy.target.dto.TargetKindDto;
import de.kirchrath.andy.target.dto.TargetTypeDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface TargetMapper {

    @Mapping(target = "passwordSet", expression = "java(target.password() != null)")
    @Mapping(target = "audit", source = "target")
    TargetDto toDto(Target target);

    AuditDto toAuditDto(Target target);

    TargetKind toEntity(TargetKindDto kind);

    TargetType toEntity(TargetTypeDto type);
}
