package de.kirchrath.andy.graph.services;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.graph.dto.GraphDto;
import de.kirchrath.andy.graph.dto.LifeAreaDto;
import de.kirchrath.andy.graph.dto.NodeKindDto;

@Service
public class GraphApplicationService {

    private final GraphDomainService graphDomainService;

    public GraphApplicationService(GraphDomainService graphDomainService) {
        this.graphDomainService = graphDomainService;
    }

    public GraphDto graph(
            List<LifeAreaDto> areas,
            List<NodeKindDto> kinds,
            UUID project,
            String tag,
            LocalDate from,
            LocalDate to,
            boolean all,
            int limit) {
        return graphDomainService.graph(areas, kinds, project, tag, from, to, all, limit);
    }
}
