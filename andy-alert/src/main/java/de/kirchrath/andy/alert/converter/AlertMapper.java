package de.kirchrath.andy.alert.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.alert.data.entity.Alert;
import de.kirchrath.andy.alert.data.entity.OriginSource;
import de.kirchrath.andy.alert.data.entity.AlertSeverity;
import de.kirchrath.andy.alert.data.entity.AlertStatus;
import de.kirchrath.andy.alert.data.entity.LifeArea;
import de.kirchrath.andy.alert.dto.AlertDataDto;
import de.kirchrath.andy.alert.dto.AlertDto;
import de.kirchrath.andy.alert.dto.AlertEventDto;
import de.kirchrath.andy.alert.dto.AlertListItemDto;
import de.kirchrath.andy.alert.dto.AlertStatusDto;
import de.kirchrath.andy.alert.dto.AuditDto;
import de.kirchrath.andy.alert.dto.ElementOriginDto;
import de.kirchrath.andy.alert.dto.LifeAreaDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface AlertMapper {

    @Mapping(target = "origin", source = ".", conditionExpression = "java(alert.originSource() != null)")
    AlertDataDto toDataDto(Alert alert);

    AuditDto toAuditDto(Alert alert);

    @Mapping(target = "data", source = "alert")
    @Mapping(target = "audit", source = "alert")
    AlertDto toDto(Alert alert);

    @Mapping(target = "audit", source = "alert")
    @Mapping(target = "data", source = "alert")
    AlertEventDto toEventDto(Alert alert);

    AlertListItemDto toListItemDto(Alert alert);

    AlertStatus toEntity(AlertStatusDto status);

    AlertSeverity toEntity(de.kirchrath.andy.alert.dto.core.AlertSeverityDto severity);

    LifeArea toEntity(LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.andy.alert.dto.core.LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.andy.alert.dto.kafka.LifeAreaDto area);

    @Mapping(target = "source", source = "originSource")
    @Mapping(target = "from", source = "originFrom")
    @Mapping(target = "subject", source = "originSubject")
    ElementOriginDto toOriginDto(Alert alert);

    OriginSource toEntity(de.kirchrath.andy.alert.dto.core.InboundEventSourceDto source);
}
