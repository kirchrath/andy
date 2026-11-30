package de.kirchrath.andy.graph.dto;

import java.util.List;

/**
 * @param truncated whether the limit left out matching elements
 * @param matchingElements how many elements (tasks, notes, appointments, alerts, projects) match the filters
 * @param shownElements how many of them are shown
 */
public record GraphDto(
        List<GraphNodeDto> nodes,
        List<GraphEdgeDto> edges,
        boolean truncated,
        long matchingElements,
        long shownElements) {
}
