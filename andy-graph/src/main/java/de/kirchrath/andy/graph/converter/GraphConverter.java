package de.kirchrath.andy.graph.converter;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.graph.data.entity.GraphEdge;
import de.kirchrath.andy.graph.data.entity.GraphNode;
import de.kirchrath.andy.graph.data.entity.LifeArea;
import de.kirchrath.andy.graph.data.entity.NodeKind;
import de.kirchrath.andy.graph.dto.EdgeKindDto;
import de.kirchrath.andy.graph.dto.GraphEdgeDto;
import de.kirchrath.andy.graph.dto.GraphNodeDto;
import de.kirchrath.andy.graph.dto.LifeAreaDto;
import de.kirchrath.andy.graph.dto.NodeKindDto;

@Component
public class GraphConverter {

    public GraphNodeDto toDto(GraphNode node) {
        return new GraphNodeDto(node.id(), NodeKindDto.valueOf(node.kind().name()),
                LifeAreaDto.valueOf(node.area().name()), node.label(), node.status(), node.active(), node.day());
    }

    public GraphEdgeDto toDto(GraphEdge edge) {
        return new GraphEdgeDto(edge.fromId(), edge.toId(), EdgeKindDto.valueOf(edge.kind().name()));
    }

    public Set<LifeArea> toAreas(Collection<LifeAreaDto> areas) {
        return areas.stream().map(area -> LifeArea.valueOf(area.name())).collect(Collectors.toSet());
    }

    public Set<NodeKind> toKinds(Collection<NodeKindDto> kinds) {
        return kinds.stream().map(kind -> NodeKind.valueOf(kind.name())).collect(Collectors.toSet());
    }
}
