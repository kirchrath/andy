package de.kirchrath.andy.graph.converter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import de.kirchrath.andy.graph.data.entity.LifeArea;
import de.kirchrath.andy.graph.data.entity.NodeKind;

/**
 * What the graph needs of an event of an element or a project. {@code rejected} marks a project that is gone (its node
 * is removed).
 */
public record ElementSnapshot(
        UUID id,
        NodeKind kind,
        LifeArea area,
        String label,
        String status,
        boolean active,
        LocalDate day,
        OffsetDateTime until,
        long version,
        OffsetDateTime changedDate,
        UUID projectId,
        List<String> tags,
        boolean rejected) {
}
