package de.kirchrath.andy.project.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.project.data.entity.LifeArea;
import de.kirchrath.andy.project.data.entity.Project;
import de.kirchrath.andy.project.data.entity.ProjectStatus;
import de.kirchrath.andy.project.dto.AuditDto;
import de.kirchrath.andy.project.dto.LifeAreaDto;
import de.kirchrath.andy.project.dto.ProjectDataDto;
import de.kirchrath.andy.project.dto.ProjectDto;
import de.kirchrath.andy.project.dto.ProjectEventDto;
import de.kirchrath.andy.project.dto.ProjectListItemDto;
import de.kirchrath.andy.project.dto.ProjectStatusDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface ProjectMapper {

    ProjectDataDto toDataDto(Project project);

    AuditDto toAuditDto(Project project);

    @Mapping(target = "data", source = "project")
    @Mapping(target = "audit", source = "project")
    ProjectDto toDto(Project project);

    @Mapping(target = "audit", source = "project")
    @Mapping(target = "data", source = "project")
    ProjectEventDto toEventDto(Project project);

    ProjectListItemDto toListItemDto(Project project);

    ProjectStatus toEntity(ProjectStatusDto status);

    LifeArea toEntity(LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.andy.project.dto.core.LifeAreaDto area);
}
