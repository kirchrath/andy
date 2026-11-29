package de.kirchrath.luna.note.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.luna.note.data.entity.ProjectProjection;

public interface ProjectProjectionRepository extends CrudRepository<ProjectProjection, UUID> {

    Optional<ProjectProjection> findByProjectId(UUID projectId);
}
