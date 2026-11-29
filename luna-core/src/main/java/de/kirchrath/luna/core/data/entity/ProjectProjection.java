package de.kirchrath.luna.core.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

import lombok.With;

/**
 * The state of a project of luna-project as luna-core knows it: the areas and names the AI chooses from.
 * {@code version} is the version of the project event; proposals of luna-core itself start with -1 until luna-project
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
