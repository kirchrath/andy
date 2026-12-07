package de.kirchrath.andy.task.services;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.platform.api.TagNames;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskTag;
import de.kirchrath.andy.task.data.repository.TaskTagRepository;

/**
 * The tags of tasks. They are stored in an own table; the task carries them as a transient list, which this class fills and
 * replaces (see {@link TagNames} for the rules).
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TaskTags {

    private final TaskTagRepository taskTagRepository;
    private final JdbcAggregateTemplate aggregateTemplate;

    public TaskTags(TaskTagRepository taskTagRepository, JdbcAggregateTemplate aggregateTemplate) {
        this.taskTagRepository = taskTagRepository;
        this.aggregateTemplate = aggregateTemplate;
    }

    public Task load(Task task) {
        return task.toBuilder().tags(names(taskTagRepository.findByTaskId(task.id()))).build();
    }

    /** The tasks with their tags, loaded with one query. */
    public List<Task> load(List<Task> tasks) {
        var byId = taskTagRepository.findByTaskIdIn(tasks.stream().map(Task::id).toList()).stream()
                .collect(Collectors.groupingBy(TaskTag::taskId));
        return tasks.stream()
                .map(task -> task.toBuilder().tags(names(byId.getOrDefault(task.id(), List.of()))).build())
                .toList();
    }

    /** Replaces the tags of the saved task by the normalized given ones and returns the task with them. */
    public Task replace(Task task, List<String> tags) {
        var normalized = TagNames.normalize(tags, TagNames.MAX_PER_ELEMENT);
        taskTagRepository.deleteByTaskId(task.id());
        aggregateTemplate.insertAll(normalized.stream().map(tag -> new TaskTag(null, task.id(), tag)).toList());
        return task.toBuilder().tags(normalized.stream().sorted().toList()).build();
    }

    /** The ids of the tasks that have the tag. */
    public Set<UUID> idsOf(String tag) {
        var normalized = TagNames.normalize(List.of(tag), 1);
        return normalized.isEmpty() ? Set.of() : taskTagRepository.findByTag(normalized.getFirst()).stream()
                .map(TaskTag::taskId)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** All tags of all tasks, sorted. */
    public List<String> all() {
        return taskTagRepository.findAll().stream()
                .map(TaskTag::tag)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private static List<String> names(List<TaskTag> tags) {
        return tags.stream().map(TaskTag::tag).sorted().toList();
    }
}
