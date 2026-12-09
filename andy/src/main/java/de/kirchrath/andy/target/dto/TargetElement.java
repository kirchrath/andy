package de.kirchrath.andy.target.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * An element as the targets get it, whatever the kind of target: kept as JSON in {@code target_sync} until it is sent.
 * Appointments have {@code start} (and {@code end}, {@code allDay}, {@code location}) and may be {@code cancelled}; tasks have
 * {@code due}, {@code priority} and may be {@code done}; notes have {@code description} (the summary), {@code tags} and may be {@code archived}; items of the shopping list have the text as {@code title}, are {@code done} when checked and {@code deleted} when removed from the list. {@code link} leads back to the element in Andy, {@code version} is its version.
 */
public record TargetElement(
        UUID id,
        long version,
        String title,
        String description,
        String link,
        OffsetDateTime start,
        OffsetDateTime end,
        boolean allDay,
        String location,
        boolean cancelled,
        OffsetDateTime due,
        TargetPriority priority,
        boolean done,
        OffsetDateTime doneDate,
        List<String> tags,
        boolean archived,
        boolean deleted) {
}
