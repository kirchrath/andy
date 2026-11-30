package de.kirchrath.andy.graph.dto;

import java.util.UUID;

public record GraphEdgeDto(UUID source, UUID target, EdgeKindDto kind) {
}
