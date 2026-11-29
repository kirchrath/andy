package de.kirchrath.andy.kafka.services;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ClusterScheduler {

    private final ClusterApplicationService clusterApplicationService;

    public ClusterScheduler(ClusterApplicationService clusterApplicationService) {
        this.clusterApplicationService = clusterApplicationService;
    }

    @Scheduled(initialDelayString = "${app.sources.poll-interval}", fixedDelayString = "${app.sources.poll-interval}")
    public void pollClusters() {
        clusterApplicationService.findClusterNames().forEach(clusterApplicationService::poll);
    }
}
