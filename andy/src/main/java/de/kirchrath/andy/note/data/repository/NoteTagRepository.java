package de.kirchrath.andy.note.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.note.data.entity.NoteTag;

public interface NoteTagRepository extends ListCrudRepository<NoteTag, UUID> {

    List<NoteTag> findByNoteId(UUID noteId);

    List<NoteTag> findByNoteIdIn(Collection<UUID> noteIds);

    List<NoteTag> findByTag(String tag);

    void deleteByNoteId(UUID noteId);
}
