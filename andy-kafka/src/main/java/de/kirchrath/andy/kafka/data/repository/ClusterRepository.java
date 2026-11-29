package de.kirchrath.andy.kafka.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.kafka.data.entity.Cluster;

public interface ClusterRepository extends CrudRepository<Cluster, UUID> {

    Optional<Cluster> findByName(String name);
}
