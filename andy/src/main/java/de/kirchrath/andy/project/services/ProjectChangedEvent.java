package de.kirchrath.andy.project.services;

import de.kirchrath.andy.project.api.ProjectEventDto;

/** Raised inside the transaction after a project was created or changed; sent to Kafka and the clients after the commit. */
public record ProjectChangedEvent(ProjectEventDto project) {
}
