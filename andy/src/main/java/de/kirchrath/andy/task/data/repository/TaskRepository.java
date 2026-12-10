package de.kirchrath.andy.task.data.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskStatus;

public interface TaskRepository extends ListCrudRepository<Task, UUID>, PagingAndSortingRepository<Task, UUID> {

    Page<Task> findByStatus(TaskStatus status, Pageable pageable);

    List<Task> findByDueDateGreaterThanEqualAndDueDateLessThan(OffsetDateTime from, OffsetDateTime to, Sort sort);

    List<Task> findByProjectIdAndEditedFalse(UUID projectId);
}
