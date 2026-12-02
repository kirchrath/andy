package de.kirchrath.andy.ask.dto;

import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * An element as the model sees it; dates are in the time zone of the user. {@code text} is shortened in search results
 * ({@code textShortened}); {@code getElement} returns it in full.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ElementViewDto(
        UUID id,
        ElementKindDto kind,
        String title,
        String text,
        Boolean textShortened,
        String status,
        boolean current,
        String due,
        String start,
        String end,
        Boolean allDay,
        String location,
        UUID projectId,
        String project,
        List<String> tags,
        String created,
        String changed) {
}
