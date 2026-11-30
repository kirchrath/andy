package de.kirchrath.andy.graph.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

/** An edge from an element to its project, a tag or its day. */
public record GraphEdge(@Id Long id, UUID fromId, UUID toId, EdgeKind kind) {
}
