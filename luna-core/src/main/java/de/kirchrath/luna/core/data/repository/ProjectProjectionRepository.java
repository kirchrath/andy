package de.kirchrath.luna.core.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.luna.core.data.entity.LifeArea;
import de.kirchrath.luna.core.data.entity.ProjectProjection;
import de.kirchrath.luna.core.data.entity.ProjectStatus;

public interface ProjectProjectionRepository extends CrudRepository<ProjectProjection, UUID> {

    Optional<ProjectProjection> findByProjectId(UUID projectId);

    List<ProjectProjection> findByAreaAndStatusIn(LifeArea area, Collection<ProjectStatus> statuses);

    Optional<ProjectProjection> findByAreaAndNameKeyAndStatusNot(LifeArea area, String nameKey, ProjectStatus status);
}
