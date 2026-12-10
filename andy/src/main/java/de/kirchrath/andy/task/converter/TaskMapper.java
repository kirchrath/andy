package de.kirchrath.andy.task.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.platform.api.AuditDto;
import de.kirchrath.andy.platform.api.ElementOriginDto;
import de.kirchrath.andy.task.api.TaskDataDto;
import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.task.api.TaskPriorityDto;
import de.kirchrath.andy.task.api.TaskSourceDto;
import de.kirchrath.andy.task.api.TaskStatusDto;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskPriority;
import de.kirchrath.andy.task.data.entity.TaskSource;
import de.kirchrath.andy.task.data.entity.TaskStatus;
import de.kirchrath.andy.task.dto.TaskDto;
import de.kirchrath.andy.task.dto.TaskListItemDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface TaskMapper {

    @Mapping(target = "origin", source = ".",
            conditionExpression = "java(task.originSourceId() != null || task.originFrom() != null || task.originSubject() != null)")
    TaskDataDto toDataDto(Task task);

    AuditDto toAuditDto(Task task);

    @Mapping(target = "data", source = "task")
    @Mapping(target = "audit", source = "task")
    TaskDto toDto(Task task);

    @Mapping(target = "audit", source = "task")
    @Mapping(target = "data", source = "task")
    TaskEventDto toEventDto(Task task);

    TaskListItemDto toListItemDto(Task task);

    @Mapping(target = "sourceId", source = "originSourceId")
    @Mapping(target = "from", source = "originFrom")
    @Mapping(target = "subject", source = "originSubject")
    ElementOriginDto toOriginDto(Task task);

    TaskStatus toEntity(TaskStatusDto status);

    TaskSource toEntity(TaskSourceDto source);

    TaskPriority toEntity(TaskPriorityDto priority);
}
