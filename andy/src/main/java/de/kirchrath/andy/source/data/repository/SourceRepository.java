package de.kirchrath.andy.source.data.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.source.data.entity.Source;

public interface SourceRepository extends ListCrudRepository<Source, UUID> {

    List<Source> findByOwner(String owner, Sort sort);

    Optional<Source> findByIdAndOwner(UUID id, String owner);
}
