package de.kirchrath.andy.ask.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * What to look for in one life area. {@code kinds} empty means all kinds. {@code text}: every word must occur in the title, the
 * text or a tag. {@code from} and {@code to} (both inclusive, in the time zone of the user) limit by the date of the element:
 * the due date of a task, the time span of an appointment, the creation date of a note or alert; elements without such a date
 * do not match. Without {@code includeHistory} only current elements match.
 */
public record ElementSearchDto(
        List<ElementKindDto> kinds,
        String text,
        String tag,
        UUID projectId,
        boolean includeHistory,
        LocalDate from,
        LocalDate to,
        ElementSortDto sort,
        Integer limit) {
}
