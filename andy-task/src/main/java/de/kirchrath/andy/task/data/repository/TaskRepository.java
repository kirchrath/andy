package de.kirchrath.andy.task.data.repository;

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

import de.kirchrath.andy.task.data.entity.LifeArea;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskSource;
import de.kirchrath.andy.task.data.entity.TaskStatus;

public interface TaskRepository extends CrudRepository<Task, UUID>, PagingAndSortingRepository<Task, UUID> {

    Optional<Task> findBySourceAndSourceId(TaskSource source, UUID sourceId);

    List<Task> findByProjectId(UUID projectId);

    Page<Task> findByAreaInAndProjectId(Collection<LifeArea> areas, UUID projectId, Pageable pageable);

    Page<Task> findByStatusAndAreaInAndProjectId(
            TaskStatus status, Collection<LifeArea> areas, UUID projectId, Pageable pageable);

    Page<Task> findByAreaIn(Collection<LifeArea> areas, Pageable pageable);

    Page<Task> findByStatusAndAreaIn(TaskStatus status, Collection<LifeArea> areas, Pageable pageable);

    List<Task> findByDueDateGreaterThanEqualAndDueDateLessThanAndAreaIn(
            OffsetDateTime from, OffsetDateTime to, Collection<LifeArea> areas, Sort sort);

    List<Task> findByDueDateGreaterThanEqualAndDueDateLessThanAndAreaInAndProjectId(
            OffsetDateTime from, OffsetDateTime to, Collection<LifeArea> areas, UUID projectId, Sort sort);
}
