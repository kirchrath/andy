package de.kirchrath.andy.kafka.services;

import java.util.List;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.kafka.dto.ClusterDto;
import de.kirchrath.andy.kafka.dto.ClusterListDto;

@Service
public class ClusterApplicationService {

    private final ClusterDomainService clusterDomainService;

    public ClusterApplicationService(ClusterDomainService clusterDomainService) {
        this.clusterDomainService = clusterDomainService;
    }

    public ClusterListDto listClusters() {
        return clusterDomainService.listClusters();
    }

    public ClusterDto changeEnabled(String name, boolean enabled) {
        return clusterDomainService.changeEnabled(name, enabled);
    }

    public List<String> findClusterNames() {
        return clusterDomainService.findClusterNames();
    }

    public void poll(String name) {
        clusterDomainService.poll(name);
    }
}
