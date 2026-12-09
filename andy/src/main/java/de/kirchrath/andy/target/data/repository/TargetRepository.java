package de.kirchrath.andy.target.data.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.target.data.entity.Target;
import de.kirchrath.andy.target.data.entity.TargetKind;

public interface TargetRepository extends ListCrudRepository<Target, UUID> {

    List<Target> findByOwner(String owner, Sort sort);

    Optional<Target> findByIdAndOwner(UUID id, String owner);

    Optional<Target> findByOwnerAndKind(String owner, TargetKind kind);

    List<Target> findByKind(TargetKind kind);

    boolean existsByOwnerAndKind(String owner, TargetKind kind);
}
