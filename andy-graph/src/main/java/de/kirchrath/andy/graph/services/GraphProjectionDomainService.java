package de.kirchrath.andy.graph.services;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.UUID;

import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.graph.converter.ElementSnapshot;
import de.kirchrath.andy.graph.converter.ElementSnapshotConverter;
import de.kirchrath.andy.graph.data.entity.EdgeKind;
import de.kirchrath.andy.graph.data.entity.GraphEdge;
import de.kirchrath.andy.graph.data.entity.GraphNode;
import de.kirchrath.andy.graph.data.entity.LifeArea;
import de.kirchrath.andy.graph.data.entity.NodeKind;
import de.kirchrath.andy.graph.data.repository.GraphEdgeRepository;
import de.kirchrath.andy.graph.data.repository.GraphNodeRepository;
import de.kirchrath.andy.graph.dto.alert.AlertEventDto;
import de.kirchrath.andy.graph.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.graph.dto.contract.ContractEventDto;
import de.kirchrath.andy.graph.dto.invoice.InvoiceEventDto;
import de.kirchrath.andy.graph.dto.shopping.ShoppingItemEventDto;
import de.kirchrath.andy.graph.dto.note.NoteEventDto;
import de.kirchrath.andy.graph.dto.project.ProjectEventDto;
import de.kirchrath.andy.graph.dto.task.TaskEventDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Keeps the graph up to date: every event of an element or project sets its node and replaces its edges (to its
 * project, its tags and its day); only newer versions change anything. Tags and days are hubs of an area; a hub
 * without edges is removed.
 */
@Slf4j
@Service
@Transactional
public class GraphProjectionDomainService {

    private final GraphNodeRepository graphNodeRepository;
    private final GraphEdgeRepository graphEdgeRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ElementSnapshotConverter converter;
    private final TimeProvider timeProvider;

    public GraphProjectionDomainService(
            GraphNodeRepository graphNodeRepository,
            GraphEdgeRepository graphEdgeRepository,
            JdbcAggregateTemplate aggregateTemplate,
            ElementSnapshotConverter converter,
            TimeProvider timeProvider) {
        this.graphNodeRepository = graphNodeRepository;
        this.graphEdgeRepository = graphEdgeRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.converter = converter;
        this.timeProvider = timeProvider;
    }

    public void process(TaskEventDto event) {
        apply(converter.fromTask(event));
    }

    public void process(NoteEventDto event) {
        apply(converter.fromNote(event));
    }

    public void process(AppointmentEventDto event) {
        apply(converter.fromAppointment(event));
    }

    public void process(InvoiceEventDto event) {
        apply(converter.fromInvoice(event));
    }

    public void process(ContractEventDto event) {
        apply(converter.fromContract(event));
    }

    public void process(ShoppingItemEventDto event) {
        apply(converter.fromShoppingItem(event));
    }

    public void process(AlertEventDto event) {
        apply(converter.fromAlert(event));
    }

    public void process(ProjectEventDto event) {
        apply(converter.fromProject(event));
    }

    private void apply(ElementSnapshot snapshot) {
        var existing = graphNodeRepository.findById(snapshot.id());
        if (existing.isPresent() && existing.get().elementVersion() >= snapshot.version()) {
            log.debug("Ignored {} {} in version {}; version {} was processed already",
                    snapshot.kind(), snapshot.id(), snapshot.version(), existing.get().elementVersion());
            return;
        }
        if (snapshot.rejected()) {
            remove(snapshot.id());
            return;
        }
        var node = new GraphNode(snapshot.id(), snapshot.kind(), snapshot.area(), snapshot.label(), snapshot.status(),
                snapshot.active(), snapshot.day(), snapshot.until(), snapshot.version(), snapshot.changedDate());
        if (existing.isPresent()) {
            aggregateTemplate.update(node);
        } else {
            aggregateTemplate.insert(node);
        }
        replaceEdges(snapshot);
    }

    /** A rejected project is gone; the edges of elements that still point to it end nowhere and are not shown. */
    private void remove(UUID id) {
        if (graphNodeRepository.existsById(id)) {
            graphNodeRepository.deleteById(id);
        }
        graphEdgeRepository.deleteByFromId(id);
        graphEdgeRepository.deleteByToId(id);
    }

    private void replaceEdges(ElementSnapshot snapshot) {
        var previous = graphEdgeRepository.findByFromId(snapshot.id()).stream().map(GraphEdge::toId).toList();
        var edges = new ArrayList<GraphEdge>();
        if (snapshot.projectId() != null) {
            edges.add(new GraphEdge(null, snapshot.id(), snapshot.projectId(), EdgeKind.IN_PROJECT));
        }
        for (var tag : snapshot.tags().stream().distinct().toList()) {
            var hub = converter.tagNodeId(snapshot.area(), tag);
            ensureHub(hub, NodeKind.TAG, snapshot.area(), tag, null);
            edges.add(new GraphEdge(null, snapshot.id(), hub, EdgeKind.HAS_TAG));
        }
        if (snapshot.day() != null) {
            var hub = converter.dayNodeId(snapshot.area(), snapshot.day());
            ensureHub(hub, NodeKind.DAY, snapshot.area(), snapshot.day().toString(), snapshot.day());
            edges.add(new GraphEdge(null, snapshot.id(), hub, EdgeKind.ON_DAY));
        }
        graphEdgeRepository.deleteByFromId(snapshot.id());
        aggregateTemplate.insertAll(edges);
        var kept = edges.stream().map(GraphEdge::toId).toList();
        previous.stream().filter(target -> !kept.contains(target)).forEach(this::removeHubWithoutEdges);
    }

    private void ensureHub(UUID id, NodeKind kind, LifeArea area, String label, LocalDate day) {
        if (!graphNodeRepository.existsById(id)) {
            aggregateTemplate.insert(
                    new GraphNode(id, kind, area, label, null, true, day, null, 0, timeProvider.now()));
        }
    }

    private void removeHubWithoutEdges(UUID id) {
        graphNodeRepository.findById(id)
                .filter(node -> node.kind().isHub())
                .filter(node -> graphEdgeRepository.countByToId(id) == 0)
                .ifPresent(node -> graphNodeRepository.deleteById(id));
    }
}
