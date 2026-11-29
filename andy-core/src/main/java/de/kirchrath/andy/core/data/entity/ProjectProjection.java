package de.kirchrath.andy.core.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

import lombok.With;

/**
 * The state of a project of andy-project as andy-core knows it: the areas and names the AI chooses from.
 * {@code version} is the version of the project event; proposals of andy-core itself start with -1 until andy-project
 * reports them. Like the projections of the element services it has no optimistic lock and no audit fields.
 */
public record ProjectProjection(
        @With @Id UUID id,
        UUID projectId,
        long version,
        LifeArea area,
        String name,
        String nameKey,
        String description,
        ProjectStatus status) implements EntityWithId<ProjectProjection> {
}
