package de.kirchrath.andy.note.services;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteTag;
import de.kirchrath.andy.note.data.repository.NoteTagRepository;

/**
 * The tags of notes. They are stored in an own table; the note carries them as a transient list, which this class fills
 * and replaces. Tags are lowercase, trimmed, have single spaces, are at most {@value #MAX_LENGTH} characters long and
 * a note has at most {@value #MAX_TAGS} of them.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class NoteTags {

    public static final int MAX_TAGS = 20;
    public static final int MAX_LENGTH = 30;

    private final NoteTagRepository noteTagRepository;
    private final JdbcAggregateTemplate aggregateTemplate;

    public NoteTags(NoteTagRepository noteTagRepository, JdbcAggregateTemplate aggregateTemplate) {
        this.noteTagRepository = noteTagRepository;
        this.aggregateTemplate = aggregateTemplate;
    }

    /** Trimmed, lowercase, single spaces, without a leading "#", cut to the maximum length, no duplicates. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public List<String> normalize(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        return tags.stream()
                .filter(Objects::nonNull)
                .map(tag -> tag.strip().replaceFirst("^#+", "").strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " "))
                .map(tag -> tag.length() > MAX_LENGTH ? tag.substring(0, MAX_LENGTH).strip() : tag)
                .filter(tag -> !tag.isEmpty())
                .distinct()
                .limit(MAX_TAGS)
                .toList();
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
        var normalized = normalize(tags);
        noteTagRepository.deleteByNoteId(note.id());
        aggregateTemplate.insertAll(normalized.stream().map(tag -> new NoteTag(null, note.id(), tag)).toList());
        return note.toBuilder().tags(normalized.stream().sorted().toList()).build();
    }

    /** The ids of the notes that have the tag. */
    public Set<UUID> idsOf(String tag) {
        return noteTagRepository.findByTag(normalizeOne(tag)).stream()
                .map(NoteTag::noteId)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** All tags of the given notes, sorted. */
    public List<String> tagsOf(Collection<UUID> noteIds) {
        return noteTagRepository.findByNoteIdIn(noteIds).stream()
                .map(NoteTag::tag)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private String normalizeOne(String tag) {
        var normalized = normalize(List.of(tag));
        return normalized.isEmpty() ? "" : normalized.getFirst();
    }

    private List<String> names(List<NoteTag> tags) {
        return tags.stream().map(NoteTag::tag).sorted().toList();
    }
}
