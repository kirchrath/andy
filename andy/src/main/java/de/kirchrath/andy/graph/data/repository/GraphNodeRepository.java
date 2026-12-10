package de.kirchrath.andy.graph.data.repository;

import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.graph.data.entity.GraphNode;

public interface GraphNodeRepository extends CrudRepository<GraphNode, UUID> {
}
