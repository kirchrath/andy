package de.kirchrath.andy.ask.data.entity;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.annotation.Id;

/**
 * What the questions to Andy are answered from: a task, note, appointment, alert or project as its last event described it.
 * {@code elementVersion} is the version of that event, not an optimistic lock: only newer events change the element.
 * {@code active} tells whether the element is current (open task, active note, scheduled appointment, which is also over after {@code endDate},
 * open or acknowledged alert, active project). {@code body} is the free text (description, summary, message). The time
 * fields are set for the kinds that have them: {@code dueDate} (task), {@code startDate} and {@code endDate}
 * (appointment, {@code endDate} is when it is over), {@code createdDate} and {@code changedDate} (all).
 */
public record AskElement(
        @Id UUID id,
        ElementKind kind,
        LifeArea area,
        String title,
        String body,
        String status,
        boolean active,
        OffsetDateTime dueDate,
        OffsetDateTime startDate,
        OffsetDateTime endDate,
        boolean allDay,
        String location,
        UUID projectId,
        List<String> tags,
        long elementVersion,
        OffsetDateTime createdDate,
        OffsetDateTime changedDate) {
}
