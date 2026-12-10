package de.kirchrath.andy.graph.converter;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import de.kirchrath.andy.graph.data.entity.NodeKind;

/**
 * What the graph needs of an event of an element or a project. {@code gone} marks an element that was removed or a project that
 * was rejected (its node is removed).
 */
public record ElementSnapshot(
        UUID id,
        NodeKind kind,
        String label,
        String status,
        boolean active,
        LocalDate day,
        OffsetDateTime until,
        long version,
        OffsetDateTime changedDate,
        UUID projectId,
        UUID contractId,
        List<String> tags,
        boolean gone) {
}
