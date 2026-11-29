package de.kirchrath.luna.project.services;

import de.kirchrath.luna.project.dto.ProjectEventDto;

/** Published within the transaction after a project was created or changed; sent to Kafka and clients after commit. */
public record ProjectChangedEvent(ProjectEventDto project) {
}
