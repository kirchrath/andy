package de.kirchrath.andy.note.data.repository;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import java.util.List;

public interface NoteRepository extends ListCrudRepository<Note, UUID>, PagingAndSortingRepository<Note, UUID> {

    Page<Note> findByStatus(NoteStatus status, Pageable pageable);

    List<Note> findByProjectIdAndEditedFalse(UUID projectId);
}
