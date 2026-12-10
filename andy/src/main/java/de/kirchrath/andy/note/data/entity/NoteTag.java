package de.kirchrath.andy.note.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.With;

/** One tag of a note; no audit fields and no optimistic lock, the tags of a note are always replaced as a whole. */
public record NoteTag(@With @Id UUID id, UUID noteId, String tag) implements EntityWithId<NoteTag> {
}
