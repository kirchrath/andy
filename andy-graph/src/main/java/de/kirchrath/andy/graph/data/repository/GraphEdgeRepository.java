package de.kirchrath.andy.graph.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.graph.data.entity.EdgeKind;
import de.kirchrath.andy.graph.data.entity.GraphEdge;

public interface GraphEdgeRepository extends CrudRepository<GraphEdge, Long> {

    List<GraphEdge> findByFromId(UUID fromId);

    List<GraphEdge> findByFromIdIn(Collection<UUID> fromIds);

    List<GraphEdge> findByToIdAndKind(UUID toId, EdgeKind kind);

    List<GraphEdge> findByToIdInAndKind(Collection<UUID> toIds, EdgeKind kind);

    long countByToId(UUID toId);

    void deleteByFromId(UUID fromId);

    void deleteByToId(UUID toId);
}
