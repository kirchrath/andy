package de.kirchrath.andy.ask.dto;

import java.util.List;

/** The hits of a search; {@code truncated} is set if there are more than {@code elements} (see {@code total}). */
public record ElementSearchResultDto(long total, boolean truncated, List<ElementViewDto> elements) {
}
