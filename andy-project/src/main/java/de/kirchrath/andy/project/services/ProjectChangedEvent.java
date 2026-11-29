package de.kirchrath.andy.project.services;

import de.kirchrath.andy.project.dto.ProjectEventDto;

/** Published within the transaction after a project was created or changed; sent to Kafka and clients after commit. */
public record ProjectChangedEvent(ProjectEventDto project) {
}
