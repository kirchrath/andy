package de.kirchrath.andy.analysis.data.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.analysis.data.entity.Input;
import de.kirchrath.andy.analysis.data.entity.InputStatus;

public interface InputRepository extends ListCrudRepository<Input, UUID>, PagingAndSortingRepository<Input, UUID> {

    boolean existsBySourceIdAndExternalId(UUID sourceId, String externalId);

    long countByStatus(InputStatus status);

    List<Input> findByStatusAndQueuedAtBefore(InputStatus status, OffsetDateTime queuedBefore);

    List<Input> findByStatusAndNextAttemptAtLessThanEqual(InputStatus status, OffsetDateTime due, Sort sort,
            Limit limit);
}
