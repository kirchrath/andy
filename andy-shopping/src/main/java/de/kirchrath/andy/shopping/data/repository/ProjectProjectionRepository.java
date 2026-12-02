package de.kirchrath.andy.shopping.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.shopping.data.entity.ProjectProjection;

public interface ProjectProjectionRepository extends CrudRepository<ProjectProjection, UUID> {

    Optional<ProjectProjection> findByProjectId(UUID projectId);
}
