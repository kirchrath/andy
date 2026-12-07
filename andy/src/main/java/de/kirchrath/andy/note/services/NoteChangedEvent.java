package de.kirchrath.andy.note.services;

import de.kirchrath.andy.note.api.NoteEventDto;

/** Raised inside the transaction after a note was created or changed; sent to Kafka and the clients after the commit. */
public record NoteChangedEvent(NoteEventDto note) {
}
