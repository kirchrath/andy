package de.kirchrath.andy.note.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.note.data.entity.LifeArea;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteSource;
import de.kirchrath.andy.note.data.entity.NoteStatus;

public interface NoteRepository extends CrudRepository<Note, UUID>, PagingAndSortingRepository<Note, UUID> {

    Optional<Note> findBySourceAndSourceId(NoteSource source, UUID sourceId);

    List<Note> findByProjectId(UUID projectId);

    Page<Note> findByAreaInAndProjectId(Collection<LifeArea> areas, UUID projectId, Pageable pageable);

    Page<Note> findByStatusAndAreaInAndProjectId(
            NoteStatus status, Collection<LifeArea> areas, UUID projectId, Pageable pageable);

    Page<Note> findByAreaIn(Collection<LifeArea> areas, Pageable pageable);

    Page<Note> findByStatusAndAreaIn(NoteStatus status, Collection<LifeArea> areas, Pageable pageable);
}
