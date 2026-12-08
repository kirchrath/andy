package de.kirchrath.andy.graph.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param truncated        whether the limit left out matching elements
 * @param matchingElements how many elements (tasks, notes, appointments, contracts, invoices, projects) match the filters
 * @param shownElements    how many of them are shown
 */
public record GraphDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<GraphNodeDto> nodes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<GraphEdgeDto> edges,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean truncated,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long matchingElements,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long shownElements) {
}
