package de.kirchrath.luna.appointment.converter;

import org.springframework.stereotype.Component;

import de.kirchrath.luna.appointment.data.entity.ProjectProjection;
import de.kirchrath.luna.appointment.dto.project.ProjectEventDto;

@Component
public class ProjectProjectionConverter {

    private final ProjectProjectionMapper projectProjectionMapper;

    public ProjectProjectionConverter(ProjectProjectionMapper projectProjectionMapper) {
        this.projectProjectionMapper = projectProjectionMapper;
    }

    public ProjectProjection fromEvent(ProjectEventDto event) {
        return projectProjectionMapper.toEntity(event);
    }

    /** The state of a newer event; the row stays. */
    public ProjectProjection applyEvent(ProjectProjection projection, ProjectEventDto event) {
        return projectProjectionMapper.toEntity(event).withId(projection.id());
    }
}
