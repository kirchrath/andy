package de.kirchrath.andy.graph.data.entity;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.Id;

/**
 * A node of the graph. {@code elementVersion} is the version of the event of the element or project, not an optimistic
 * lock: only newer events change the node. {@code active} tells whether the element is current (open task, active note,
 * scheduled appointment, open or acknowledged alert, active project); an appointment is also over after {@code until}.
 * {@code day} is the date the element belongs to; hubs carry their name or date in {@code label}.
 */
public record GraphNode(
        @Id UUID id,
        NodeKind kind,
        LifeArea area,
        String label,
        String status,
        boolean active,
        LocalDate day,
        OffsetDateTime until,
        long elementVersion,
        OffsetDateTime changedDate) {
}
