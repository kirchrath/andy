package de.kirchrath.andy.target.data.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.target.data.entity.TargetSync;
import de.kirchrath.andy.target.data.entity.TargetSyncStatus;

public interface TargetSyncRepository extends ListCrudRepository<TargetSync, UUID> {

    List<TargetSync> findByTargetIdAndStatus(UUID targetId, TargetSyncStatus status);

    Optional<TargetSync> findByTargetIdAndElementId(UUID targetId, UUID elementId);

    List<TargetSync> findByTargetIdAndStatusInAndNextAttemptLessThanEqual(UUID targetId,
            Collection<TargetSyncStatus> statuses, OffsetDateTime now, Sort sort, Limit limit);
}
