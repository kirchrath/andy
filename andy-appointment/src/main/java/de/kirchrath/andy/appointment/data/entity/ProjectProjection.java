package de.kirchrath.andy.appointment.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

import lombok.With;

/**
 * What the service knows of a project of andy-project: its area and status decide whether an element may get it.
 * {@code version} is the version of the project event, not an optimistic lock: only newer events are processed.
 */
public record ProjectProjection(
        @With @Id UUID id, UUID projectId, long version, LifeArea area, ProjectStatus status)
        implements EntityWithId<ProjectProjection> {
}
