package de.kirchrath.andy.graph.services;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.graph.converter.ElementSnapshot;
import de.kirchrath.andy.graph.converter.ElementSnapshotConverter;
import de.kirchrath.andy.graph.data.entity.EdgeKind;
import de.kirchrath.andy.graph.data.entity.GraphEdge;
import de.kirchrath.andy.graph.data.entity.GraphNode;
import de.kirchrath.andy.graph.data.entity.NodeKind;
import de.kirchrath.andy.graph.data.repository.GraphEdgeRepository;
import de.kirchrath.andy.graph.data.repository.GraphNodeRepository;
import de.kirchrath.andy.platform.api.TimeProvider;

/**
 * Keeps the graph of the tenant of the context up to date: every event of an element or project sets its node and replaces its
 * edges (to its project, its tags, its day and an invoice to its contract); only newer versions change anything, except that an
 * element that is gone is removed at once. A hub without edges is removed.
 */
@Service
@Transactional
public class GraphProjectionDomainService {

    private static final Logger LOG = LoggerFactory.getLogger(GraphProjectionDomainService.class);

    private final GraphNodeRepository graphNodeRepository;
    private final GraphEdgeRepository graphEdgeRepository;
    private final JdbcAggregateTemplate aggregateTemplate;
    private final ElementSnapshotConverter converter;
    private final TimeProvider timeProvider;

    public GraphProjectionDomainService(GraphNodeRepository graphNodeRepository, GraphEdgeRepository graphEdgeRepository,
            JdbcAggregateTemplate aggregateTemplate, ElementSnapshotConverter converter, TimeProvider timeProvider) {
        this.graphNodeRepository = graphNodeRepository;
        this.graphEdgeRepository = graphEdgeRepository;
        this.aggregateTemplate = aggregateTemplate;
        this.converter = converter;
        this.timeProvider = timeProvider;
    }

    public void applyTask(TaskEventDto event) {
        apply(converter.fromTask(event));
    }

    public void applyNote(NoteEventDto event) {
        apply(converter.fromNote(event));
    }

    public void applyAppointment(AppointmentEventDto event) {
        apply(converter.fromAppointment(event));
    }

    public void applyContract(ContractEventDto event) {
        apply(converter.fromContract(event));
    }

    public void applyInvoice(InvoiceEventDto event) {
        apply(converter.fromInvoice(event));
    }

    public void applyProject(ProjectEventDto event) {
        apply(converter.fromProject(event));
    }

    public void apply(ElementSnapshot snapshot) {
        var existing = graphNodeRepository.findById(snapshot.id());
        if (snapshot.gone()) {
            remove(snapshot.id());
            return;
        }
        if (existing.isPresent() && existing.get().elementVersion() >= snapshot.version()) {
            LOG.debug("Ignored {} {} in version {}; version {} was processed already", snapshot.kind(), snapshot.id(),
                    snapshot.version(), existing.get().elementVersion());
            return;
        }
        var node = new GraphNode(snapshot.id(), snapshot.kind(), snapshot.label(), snapshot.status(), snapshot.active(),
                snapshot.day(), snapshot.until(), snapshot.version(), snapshot.changedDate());
        if (existing.isPresent()) {
            aggregateTemplate.update(node);
        } else {
            aggregateTemplate.insert(node);
        }
        replaceEdges(snapshot);
    }

    /** A removed element or rejected project is gone; the edges of elements that still point to it end nowhere and are not shown. */
    private void remove(UUID id) {
        var previous = graphEdgeRepository.findByFromId(id).stream().map(GraphEdge::toId).toList();
        graphNodeRepository.findById(id).ifPresent(node -> graphNodeRepository.deleteById(id));
        graphEdgeRepository.deleteByFromId(id);
        graphEdgeRepository.deleteByToId(id);
        previous.forEach(this::removeHubWithoutEdges);
    }

    private void replaceEdges(ElementSnapshot snapshot) {
        var previous = graphEdgeRepository.findByFromId(snapshot.id()).stream().map(GraphEdge::toId).toList();
        var edges = new ArrayList<GraphEdge>();
        if (snapshot.projectId() != null) {
            edges.add(new GraphEdge(null, snapshot.id(), snapshot.projectId(), EdgeKind.IN_PROJECT));
        }
        if (snapshot.contractId() != null) {
            edges.add(new GraphEdge(null, snapshot.id(), snapshot.contractId(), EdgeKind.OF_CONTRACT));
        }
        for (var tag : snapshot.tags().stream().distinct().toList()) {
            var hub = converter.tagNodeId(tag);
            ensureHub(hub, NodeKind.TAG, tag, null);
            edges.add(new GraphEdge(null, snapshot.id(), hub, EdgeKind.HAS_TAG));
        }
        if (snapshot.day() != null) {
            var hub = converter.dayNodeId(snapshot.day());
            ensureHub(hub, NodeKind.DAY, snapshot.day().toString(), snapshot.day());
            edges.add(new GraphEdge(null, snapshot.id(), hub, EdgeKind.ON_DAY));
        }
        graphEdgeRepository.deleteByFromId(snapshot.id());
        aggregateTemplate.insertAll(edges);
        var kept = edges.stream().map(GraphEdge::toId).toList();
        previous.stream().filter(target -> !kept.contains(target)).forEach(this::removeHubWithoutEdges);
    }

    private void ensureHub(UUID id, NodeKind kind, String label, LocalDate day) {
        if (!graphNodeRepository.existsById(id)) {
            aggregateTemplate.insert(new GraphNode(id, kind, label, null, true, day, null, 0, timeProvider.now()));
        }
    }

    private void removeHubWithoutEdges(UUID id) {
        graphNodeRepository.findById(id)
                .filter(node -> node.kind().isHub())
                .filter(node -> graphEdgeRepository.countByToId(id) == 0)
                .ifPresent(node -> graphNodeRepository.deleteById(id));
    }
}
