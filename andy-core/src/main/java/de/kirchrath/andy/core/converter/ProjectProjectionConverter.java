package de.kirchrath.andy.core.converter;

import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.entity.ProjectProjection;
import de.kirchrath.andy.core.data.entity.ProjectStatus;
import de.kirchrath.andy.core.dto.project.ProjectEventDto;

@Component
public class ProjectProjectionConverter {

    /** Proposals of andy-core itself carry this version until andy-project reports them. */
    private static final long PROPOSED_VERSION = -1;

    private final ProjectProjectionMapper projectProjectionMapper;
    private final LifeAreaConverter lifeAreaConverter;

    public ProjectProjectionConverter(
            ProjectProjectionMapper projectProjectionMapper, LifeAreaConverter lifeAreaConverter) {
        this.projectProjectionMapper = projectProjectionMapper;
        this.lifeAreaConverter = lifeAreaConverter;
    }

    /** The key that names compare by: without case and surrounding blanks, as in andy-project. */
    public String nameKey(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    public ProjectProjection fromEvent(ProjectEventDto event) {
        return applyEvent(new ProjectProjection(null, event.getId(), 0, null, null, null, null, null), event);
    }

    public ProjectProjection applyEvent(ProjectProjection projection, ProjectEventDto event) {
        var data = event.getData();
        return new ProjectProjection(
                projection.id(),
                event.getId(),
                event.getAudit().getVersion(),
                lifeAreaConverter.toEntity(data.getArea()),
                data.getName(),
                nameKey(data.getName()),
                data.getDescription(),
                projectProjectionMapper.toEntity(data.getStatus()));
    }

    /** A project that andy-core proposes itself; it is known here before andy-project reports it. */
    public ProjectProjection proposed(UUID projectId, LifeArea area, String name, String description) {
        return new ProjectProjection(
                null, projectId, PROPOSED_VERSION, area, name.strip(), nameKey(name), description, ProjectStatus.PROPOSED);
    }
}
