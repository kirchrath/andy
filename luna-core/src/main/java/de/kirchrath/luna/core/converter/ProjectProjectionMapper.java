package de.kirchrath.luna.core.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.luna.core.data.entity.ProjectStatus;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface ProjectProjectionMapper {

    ProjectStatus toEntity(de.kirchrath.luna.core.dto.project.ProjectStatusDto status);
}
