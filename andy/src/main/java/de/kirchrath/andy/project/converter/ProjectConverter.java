package de.kirchrath.andy.project.converter;

import java.util.Locale;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.project.api.ProjectStatusDto;
import de.kirchrath.andy.project.data.entity.Project;
import de.kirchrath.andy.project.data.entity.ProjectStatus;
import de.kirchrath.andy.project.dto.ProjectCreateDto;
import de.kirchrath.andy.project.dto.ProjectDto;
import de.kirchrath.andy.project.dto.ProjectListItemDto;
import de.kirchrath.andy.project.dto.ProjectUpdateDto;
import de.kirchrath.andy.analysis.api.AnalysisProjectEventDto;

@Component
public class ProjectConverter {

    private final ProjectMapper projectMapper;

    public ProjectConverter(ProjectMapper projectMapper) {
        this.projectMapper = projectMapper;
    }

    /** An active project; name and description are stripped. */
    public Project fromCreate(ProjectCreateDto create) {
        return named(Project.builder().status(ProjectStatus.ACTIVE), create.name(), create.description());
    }

    /** A proposed project of the analysis; the id is the one the elements already carry. */
    public Project fromProposal(AnalysisProjectEventDto event) {
        return named(Project.builder().id(event.id()).status(ProjectStatus.PROPOSED), event.name(), event.description());
    }

    public Project applyUpdate(Project project, ProjectUpdateDto update) {
        return named(project.toBuilder(), update.name(), update.description());
    }

    public ProjectDto toDto(Project project) {
        return projectMapper.toDto(project);
    }

    public ProjectEventDto toEventDto(Project project) {
        return projectMapper.toEventDto(project);
    }

    public ProjectListItemDto toListItemDto(Project project) {
        return projectMapper.toListItemDto(project);
    }

    public ProjectStatus toEntity(ProjectStatusDto status) {
        return projectMapper.toEntity(status);
    }

    private static Project named(Project.ProjectBuilder builder, String name, String description) {
        var stripped = name.strip();
        return builder
                .name(stripped)
                .nameKey(stripped.toLowerCase(Locale.ROOT))
                .description(description == null || description.isBlank() ? null : description.strip())
                .build();
    }
}
