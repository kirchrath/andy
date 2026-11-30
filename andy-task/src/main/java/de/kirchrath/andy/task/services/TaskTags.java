package de.kirchrath.andy.task.services;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskTag;
import de.kirchrath.andy.task.data.repository.TaskTagRepository;

/**
 * The tags of tasks. They are stored in an own table; the task carries them as a transient list, which this class fills
 * and replaces. Tags are lowercase, trimmed, have single spaces, are at most {@value #MAX_LENGTH} characters long and
 * a task has at most {@value #MAX_TAGS} of them.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class TaskTags {

    public static final int MAX_TAGS = 20;
    public static final int MAX_LENGTH = 30;

    private final TaskTagRepository taskTagRepository;
    private final JdbcAggregateTemplate aggregateTemplate;

    public TaskTags(TaskTagRepository taskTagRepository, JdbcAggregateTemplate aggregateTemplate) {
        this.taskTagRepository = taskTagRepository;
        this.aggregateTemplate = aggregateTemplate;
    }

    /** Trimmed, lowercase, single spaces, without a leading "#", cut to the maximum length, no duplicates. */
    @Transactional(propagation = Propagation.SUPPORTS)
    public List<String> normalize(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        return tags.stream()
                .filter(Objects::nonNull)
                .map(tag -> tag.strip().replaceFirst("^#+", "").strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " "))
                .map(tag -> tag.length() > MAX_LENGTH ? tag.substring(0, MAX_LENGTH).strip() : tag)
                .filter(tag -> !tag.isEmpty())
                .distinct()
                .limit(MAX_TAGS)
                .toList();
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
        var normalized = normalize(tags);
        taskTagRepository.deleteByTaskId(task.id());
        aggregateTemplate.insertAll(normalized.stream().map(tag -> new TaskTag(null, task.id(), tag)).toList());
        return task.toBuilder().tags(normalized.stream().sorted().toList()).build();
    }

    /** The ids of the tasks that have the tag. */
    public Set<UUID> idsOf(String tag) {
        return taskTagRepository.findByTag(normalizeOne(tag)).stream()
                .map(TaskTag::taskId)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** All tags of the given tasks, sorted. */
    public List<String> tagsOf(Collection<UUID> taskIds) {
        return taskTagRepository.findByTaskIdIn(taskIds).stream()
                .map(TaskTag::tag)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private String normalizeOne(String tag) {
        var normalized = normalize(List.of(tag));
        return normalized.isEmpty() ? "" : normalized.getFirst();
    }

    private List<String> names(List<TaskTag> tags) {
        return tags.stream().map(TaskTag::tag).sorted().toList();
    }
}
