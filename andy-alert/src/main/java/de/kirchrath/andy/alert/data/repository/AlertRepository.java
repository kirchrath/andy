package de.kirchrath.andy.alert.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.alert.data.entity.Alert;
import de.kirchrath.andy.alert.data.entity.AlertSource;
import de.kirchrath.andy.alert.data.entity.AlertStatus;
import de.kirchrath.andy.alert.data.entity.LifeArea;

public interface AlertRepository extends CrudRepository<Alert, UUID>, PagingAndSortingRepository<Alert, UUID> {

    Optional<Alert> findBySourceAndSourceId(AlertSource source, UUID sourceId);

    List<Alert> findByProjectId(UUID projectId);

    Page<Alert> findByAreaIn(Collection<LifeArea> areas, Pageable pageable);

}
