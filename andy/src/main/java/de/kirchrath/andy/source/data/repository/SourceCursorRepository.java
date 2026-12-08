package de.kirchrath.andy.source.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.source.data.entity.SourceCursor;

public interface SourceCursorRepository extends ListCrudRepository<SourceCursor, UUID> {

    Optional<SourceCursor> findBySourceId(UUID sourceId);
}
