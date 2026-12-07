package de.kirchrath.andy.note.services;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.TagNames;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteTag;
import de.kirchrath.andy.note.data.repository.NoteTagRepository;

/**
 * The tags of notes. They are stored in an own table; the note carries them as a transient list, which this class fills and
 * replaces (see {@link TagNames} for the rules).
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class NoteTags {

    private final NoteTagRepository noteTagRepository;
    private final JdbcAggregateTemplate aggregateTemplate;

    public NoteTags(NoteTagRepository noteTagRepository, JdbcAggregateTemplate aggregateTemplate) {
        this.noteTagRepository = noteTagRepository;
        this.aggregateTemplate = aggregateTemplate;
    }

    public Note load(Note note) {
        return note.toBuilder().tags(names(noteTagRepository.findByNoteId(note.id()))).build();
    }

    /** The notes with their tags, loaded with one query. */
    public List<Note> load(List<Note> notes) {
        var byId = noteTagRepository.findByNoteIdIn(notes.stream().map(Note::id).toList()).stream()
                .collect(Collectors.groupingBy(NoteTag::noteId));
        return notes.stream()
                .map(note -> note.toBuilder().tags(names(byId.getOrDefault(note.id(), List.of()))).build())
                .toList();
    }

    /** Replaces the tags of the saved note by the normalized given ones and returns the note with them. */
    public Note replace(Note note, List<String> tags) {
        var normalized = TagNames.normalize(tags, TagNames.MAX_PER_ELEMENT);
        noteTagRepository.deleteByNoteId(note.id());
        aggregateTemplate.insertAll(normalized.stream().map(tag -> new NoteTag(null, note.id(), tag)).toList());
        return note.toBuilder().tags(normalized.stream().sorted().toList()).build();
    }

    /** The ids of the notes that have the tag. */
    public Set<UUID> idsOf(String tag) {
        var normalized = TagNames.normalize(List.of(tag), 1);
        return normalized.isEmpty() ? Set.of() : noteTagRepository.findByTag(normalized.getFirst()).stream()
                .map(NoteTag::noteId)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** All tags of all notes, sorted. */
    public List<String> all() {
        return noteTagRepository.findAll().stream()
                .map(NoteTag::tag)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private static List<String> names(List<NoteTag> tags) {
        return tags.stream().map(NoteTag::tag).sorted().toList();
    }
}
