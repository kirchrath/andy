package de.kirchrath.andy.task.services;

import de.kirchrath.andy.task.api.TaskEventDto;

/** Raised inside the transaction after a task was created or changed; sent to Kafka and the clients after the commit. */
public record TaskChangedEvent(TaskEventDto task) {
}
