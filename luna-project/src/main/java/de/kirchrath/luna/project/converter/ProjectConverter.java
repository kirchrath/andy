package de.kirchrath.luna.project.converter;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import de.kirchrath.luna.project.data.entity.LifeArea;
import de.kirchrath.luna.project.data.entity.Project;
import de.kirchrath.luna.project.data.entity.ProjectStatus;
import de.kirchrath.luna.project.dto.LifeAreaDto;
import de.kirchrath.luna.project.dto.ProjectCreateDto;
import de.kirchrath.luna.project.dto.ProjectDto;
import de.kirchrath.luna.project.dto.ProjectEventDto;
import de.kirchrath.luna.project.dto.ProjectListItemDto;
import de.kirchrath.luna.project.dto.ProjectStatusDto;
import de.kirchrath.luna.project.dto.ProjectUpdateDto;
import de.kirchrath.luna.project.dto.core.ProjectProposalEventDto;

@Component
public class ProjectConverter {

    private final ProjectMapper projectMapper;

    public ProjectConverter(ProjectMapper projectMapper) {
        this.projectMapper = projectMapper;
    }

    /** The key that makes names unique: without case and surrounding blanks. */
    public String nameKey(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    /** A new project of the user; it is active at once. */
    public Project fromCreate(ProjectCreateDto create) {
        return Project.builder()
                .name(create.name().strip())
                .nameKey(nameKey(create.name()))
                .description(blankToNull(create.description()))
                .status(ProjectStatus.ACTIVE)
                .area(projectMapper.toEntity(create.area()))
                .build();
    }

    /** A project proposed by luna-core; it keeps the id luna-core gave it. */
    public Project fromProposal(ProjectProposalEventDto proposal) {
        var data = proposal.getData();
        return Project.builder()
                .id(proposal.getId())
                .name(data.getName().strip())
                .nameKey(nameKey(data.getName()))
                .description(blankToNull(data.getDescription()))
                .status(ProjectStatus.PROPOSED)
                .area(projectMapper.toEntity(data.getArea()))
                .build();
    }

    /** The data edited by the user. */
    public Project applyUpdate(Project project, ProjectUpdateDto update) {
        return project.toBuilder()
                .name(update.name().strip())
                .nameKey(nameKey(update.name()))
                .description(blankToNull(update.description()))
                .build();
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

    /** The given areas, or all areas without any. */
    public Set<LifeArea> toAreas(List<LifeAreaDto> areas) {
        return areas.isEmpty()
                ? Set.of(LifeArea.values())
                : areas.stream().map(projectMapper::toEntity).collect(Collectors.toUnmodifiableSet());
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
