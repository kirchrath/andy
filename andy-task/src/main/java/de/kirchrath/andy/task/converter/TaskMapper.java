package de.kirchrath.andy.task.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.task.data.entity.LifeArea;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.OriginSource;
import de.kirchrath.andy.task.data.entity.TaskPriority;
import de.kirchrath.andy.task.data.entity.TaskStatus;
import de.kirchrath.andy.task.dto.AuditDto;
import de.kirchrath.andy.task.dto.ElementOriginDto;
import de.kirchrath.andy.task.dto.LifeAreaDto;
import de.kirchrath.andy.task.dto.TaskDataDto;
import de.kirchrath.andy.task.dto.TaskDto;
import de.kirchrath.andy.task.dto.TaskEventDto;
import de.kirchrath.andy.task.dto.TaskListItemDto;
import de.kirchrath.andy.task.dto.TaskPriorityDto;
import de.kirchrath.andy.task.dto.TaskStatusDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface TaskMapper {

    @Mapping(target = "origin", source = ".", conditionExpression = "java(task.originSource() != null)")
    TaskDataDto toDataDto(Task task);

    AuditDto toAuditDto(Task task);

    @Mapping(target = "data", source = "task")
    @Mapping(target = "audit", source = "task")
    TaskDto toDto(Task task);

    @Mapping(target = "audit", source = "task")
    @Mapping(target = "data", source = "task")
    TaskEventDto toEventDto(Task task);

    TaskListItemDto toListItemDto(Task task);

    TaskStatus toEntity(TaskStatusDto status);

    TaskPriority toEntity(TaskPriorityDto priority);

    TaskPriority toEntity(de.kirchrath.andy.task.dto.core.TaskPriorityDto priority);

    LifeArea toEntity(LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.andy.task.dto.core.LifeAreaDto area);

    @Mapping(target = "source", source = "originSource")
    @Mapping(target = "from", source = "originFrom")
    @Mapping(target = "subject", source = "originSubject")
    ElementOriginDto toOriginDto(Task task);

    OriginSource toEntity(de.kirchrath.andy.task.dto.core.InboundEventSourceDto source);
}
