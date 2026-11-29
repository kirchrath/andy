package de.kirchrath.luna.appointment.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.luna.appointment.data.entity.LifeArea;
import de.kirchrath.luna.appointment.data.entity.ProjectProjection;
import de.kirchrath.luna.appointment.data.entity.ProjectStatus;
import de.kirchrath.luna.appointment.dto.project.ProjectEventDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface ProjectProjectionMapper {

    @Mapping(target = "id", ignore = true)
    // EntityWithId#withId looks like a fluent setter to MapStruct; the id is set by EntityIdCallback.
    @Mapping(target = "withId", ignore = true)
    @Mapping(target = "projectId", source = "id")
    @Mapping(target = "version", source = "audit.version")
    @Mapping(target = "area", source = "data.area")
    @Mapping(target = "status", source = "data.status")
    ProjectProjection toEntity(ProjectEventDto event);

    LifeArea toEntity(de.kirchrath.luna.appointment.dto.project.LifeAreaDto area);

    ProjectStatus toEntity(de.kirchrath.luna.appointment.dto.project.ProjectStatusDto status);
}
