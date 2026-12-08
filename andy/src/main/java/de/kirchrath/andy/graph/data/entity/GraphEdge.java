package de.kirchrath.andy.graph.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

/** An edge from an element to its project, a tag, its day or (an invoice) its contract. */
public record GraphEdge(@Id Long id, UUID fromId, UUID toId, EdgeKind kind) {
}
