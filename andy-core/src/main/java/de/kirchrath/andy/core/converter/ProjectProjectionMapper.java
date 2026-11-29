package de.kirchrath.andy.core.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.core.data.entity.ProjectStatus;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface ProjectProjectionMapper {

    ProjectStatus toEntity(de.kirchrath.andy.core.dto.project.ProjectStatusDto status);
}
