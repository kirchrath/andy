package de.kirchrath.andy.alert.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

import lombok.With;

/** One tag of a alert; no audit fields and no optimistic lock, the tags of a alert are always replaced as a whole. */
public record AlertTag(@With @Id UUID id, UUID alertId, String tag) implements EntityWithId<AlertTag> {
}
