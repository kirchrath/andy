package de.kirchrath.andy.task.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.task.data.entity.TaskTag;

public interface TaskTagRepository extends ListCrudRepository<TaskTag, UUID> {

    List<TaskTag> findByTaskId(UUID taskId);

    List<TaskTag> findByTaskIdIn(Collection<UUID> taskIds);

    List<TaskTag> findByTag(String tag);

    void deleteByTaskId(UUID taskId);
}
