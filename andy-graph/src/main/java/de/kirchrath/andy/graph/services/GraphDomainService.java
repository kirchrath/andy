package de.kirchrath.andy.graph.services;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.graph.converter.ElementSnapshotConverter;
import de.kirchrath.andy.graph.converter.GraphConverter;
import de.kirchrath.andy.graph.data.entity.EdgeKind;
import de.kirchrath.andy.graph.data.entity.GraphEdge;
import de.kirchrath.andy.graph.data.entity.GraphNode;
import de.kirchrath.andy.graph.data.entity.LifeArea;
import de.kirchrath.andy.graph.data.entity.NodeKind;
import de.kirchrath.andy.graph.data.repository.GraphEdgeRepository;
import de.kirchrath.andy.graph.data.repository.GraphNodeRepository;
import de.kirchrath.andy.graph.dto.GraphDto;
import de.kirchrath.andy.graph.dto.LifeAreaDto;
import de.kirchrath.andy.graph.dto.NodeKindDto;

/**
 * Reads the graph. The elements (tasks, notes, appointments, alerts, projects) that match the filters are taken newest
 * first together with the nodes they connect to (project, tags, day) until the limit of nodes is reached. By default
 * only current elements count; elements without a date are never removed by the period.
 */
@Service
@Transactional(readOnly = true)
public class GraphDomainService {

    private static final Set<NodeKind> ELEMENT_KINDS =
            EnumSet.of(NodeKind.TASK, NodeKind.NOTE, NodeKind.APPOINTMENT, NodeKind.ALERT, NodeKind.INVOICE,
                    NodeKind.CONTRACT, NodeKind.SHOPPING_ITEM, NodeKind.PROJECT);
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("changedDate"));
    /** Postgres takes at most 32767 parameters per statement. */
    private static final int CHUNK = 5000;

    private final GraphNodeRepository graphNodeRepository;
    private final GraphEdgeRepository graphEdgeRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final GraphConverter graphConverter;
    private final ElementSnapshotConverter elementSnapshotConverter;
    private final TimeProvider timeProvider;

    public GraphDomainService(
            GraphNodeRepository graphNodeRepository,
            GraphEdgeRepository graphEdgeRepository,
            JdbcAggregateTemplate aggregateTemplate,
            GraphConverter graphConverter,
            ElementSnapshotConverter elementSnapshotConverter,
            TimeProvider timeProvider) {
        this.graphNodeRepository = graphNodeRepository;
        this.graphEdgeRepository = graphEdgeRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.graphConverter = graphConverter;
        this.elementSnapshotConverter = elementSnapshotConverter;
        this.timeProvider = timeProvider;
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
        var wanted = kinds.isEmpty() ? EnumSet.allOf(NodeKind.class) : EnumSet.copyOf(graphConverter.toKinds(kinds));
        var lifeAreas = areas.isEmpty() ? EnumSet.allOf(LifeArea.class) : EnumSet.copyOf(graphConverter.toAreas(areas));
        var elementKinds = EnumSet.copyOf(ELEMENT_KINDS);
        elementKinds.retainAll(wanted);
        var allowedIds = allowedIds(lifeAreas, project, tag);
        if (elementKinds.isEmpty() || allowedIds.isPresent() && allowedIds.get().isEmpty()) {
            return new GraphDto(List.of(), List.of(), false, 0, 0);
        }
        var criteria = criteria(lifeAreas, elementKinds, allowedIds.orElse(null), from, to, all);
        var elements = aggregateTemplate.findAll(
                Query.query(criteria), GraphNode.class, PageRequest.of(0, limit, NEWEST_FIRST));
        var edgesByElement = edgesOf(elements.getContent());
        var nodes = new LinkedHashMap<UUID, GraphNode>();
        var shown = new ArrayList<GraphNode>();
        var connected = connectedNodes(edgesByElement, wanted);
        for (var element : elements.getContent()) {
            var added = new HashSet<UUID>();
            if (!nodes.containsKey(element.id())) {
                added.add(element.id());
            }
            edgesByElement.getOrDefault(element.id(), List.of()).stream()
                    .map(GraphEdge::toId)
                    .filter(connected::containsKey)
                    .filter(id -> !nodes.containsKey(id))
                    .forEach(added::add);
            if (nodes.size() + added.size() > limit) {
                break;
            }
            nodes.put(element.id(), element);
            added.forEach(id -> nodes.putIfAbsent(id, connected.get(id)));
            shown.add(element);
        }
        var edges = shown.stream()
                .flatMap(element -> edgesByElement.getOrDefault(element.id(), List.of()).stream())
                .filter(edge -> nodes.containsKey(edge.toId()))
                .map(graphConverter::toDto)
                .toList();
        return new GraphDto(nodes.values().stream().map(graphConverter::toDto).toList(), edges,
                shown.size() < elements.getTotalElements(), elements.getTotalElements(), shown.size());
    }

    /** The ids of the elements that belong to the project and have the tag, if one of them is asked for. */
    private java.util.Optional<Set<UUID>> allowedIds(Set<LifeArea> areas, UUID project, String tag) {
        Set<UUID> ids = null;
        if (project != null) {
            ids = new HashSet<>(graphEdgeRepository.findByToIdAndKind(project, EdgeKind.IN_PROJECT).stream()
                    .map(GraphEdge::fromId).toList());
            ids.add(project);
        }
        if (tag != null) {
            var tagIds = areas.stream().map(area -> elementSnapshotConverter.tagNodeId(area, tag)).toList();
            var tagged = new HashSet<>(graphEdgeRepository.findByToIdInAndKind(tagIds, EdgeKind.HAS_TAG).stream()
                    .map(GraphEdge::fromId).toList());
            if (ids == null) {
                ids = tagged;
            } else {
                ids.retainAll(tagged);
            }
        }
        return java.util.Optional.ofNullable(ids);
    }

    private Criteria criteria(
            Set<LifeArea> areas, Set<NodeKind> kinds, Set<UUID> ids, LocalDate from, LocalDate to, boolean all) {
        var criteria = Criteria.where("kind").in(kinds).and("area").in(areas);
        if (!all) {
            criteria = criteria.and("active").isTrue()
                    .and(Criteria.where("kind").not(NodeKind.APPOINTMENT).or("until").greaterThanOrEquals(timeProvider.now()));
        }
        if (from != null || to != null) {
            var inPeriod = Criteria.empty();
            if (from != null) {
                inPeriod = inPeriod.and("day").greaterThanOrEquals(from);
            }
            if (to != null) {
                inPeriod = inPeriod.and("day").lessThanOrEquals(to);
            }
            criteria = criteria.and(Criteria.where("day").isNull().or(inPeriod));
        }
        return ids == null ? criteria : criteria.and("id").in(ids);
    }

    private Map<UUID, List<GraphEdge>> edgesOf(Collection<GraphNode> elements) {
        var ids = elements.stream().map(GraphNode::id).toList();
        var edges = new LinkedHashMap<UUID, List<GraphEdge>>();
        for (var start = 0; start < ids.size(); start += CHUNK) {
            graphEdgeRepository.findByFromIdIn(ids.subList(start, Math.min(start + CHUNK, ids.size())))
                    .forEach(edge -> edges.computeIfAbsent(edge.fromId(), id -> new ArrayList<>()).add(edge));
        }
        return edges;
    }

    /** The nodes the elements connect to (project, tags, days) that exist and of a kind that is asked for. */
    private Map<UUID, GraphNode> connectedNodes(Map<UUID, List<GraphEdge>> edgesByElement, Set<NodeKind> wanted) {
        var ids = edgesByElement.values().stream().flatMap(List::stream).map(GraphEdge::toId).distinct().toList();
        var nodes = new LinkedHashMap<UUID, GraphNode>();
        for (var start = 0; start < ids.size(); start += CHUNK) {
            graphNodeRepository.findAllById(ids.subList(start, Math.min(start + CHUNK, ids.size())))
                    .forEach(node -> {
                        if (wanted.contains(node.kind())) {
                            nodes.put(node.id(), node);
                        }
                    });
        }
        return nodes;
    }
}
