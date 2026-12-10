package de.kirchrath.andy.task.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.With;

/** One tag of a task; no audit fields and no optimistic lock, the tags of a task are always replaced as a whole. */
public record TaskTag(@With @Id UUID id, UUID taskId, String tag) implements EntityWithId<TaskTag> {
}
