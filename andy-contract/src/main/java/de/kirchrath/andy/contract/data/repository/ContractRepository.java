package de.kirchrath.andy.contract.data.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.contract.data.entity.LifeArea;
import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.ContractSource;

public interface ContractRepository extends CrudRepository<Contract, UUID>, PagingAndSortingRepository<Contract, UUID> {

    Optional<Contract> findBySourceAndSourceId(ContractSource source, UUID sourceId);

    List<Contract> findByProjectId(UUID projectId);

    Page<Contract> findByAreaIn(Collection<LifeArea> areas, Pageable pageable);

    List<Contract> findByCancellationDeadlineGreaterThanEqualAndCancellationDeadlineLessThanAndAreaIn(
            OffsetDateTime from, OffsetDateTime to, Collection<LifeArea> areas, Sort sort);

    List<Contract> findByCancellationDeadlineGreaterThanEqualAndCancellationDeadlineLessThanAndAreaInAndProjectId(
            OffsetDateTime from, OffsetDateTime to, Collection<LifeArea> areas, UUID projectId, Sort sort);
}
