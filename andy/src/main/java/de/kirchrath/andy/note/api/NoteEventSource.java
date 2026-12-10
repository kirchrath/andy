package de.kirchrath.andy.note.api;

import java.util.List;

/** Reads the notes of the tenant of the context as events; implemented in the note module, used to build the graph anew. */
public interface NoteEventSource {

    List<NoteEventDto> events();
}
