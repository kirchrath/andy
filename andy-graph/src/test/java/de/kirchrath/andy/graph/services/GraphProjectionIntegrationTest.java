package de.kirchrath.andy.graph.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import de.kirchrath.andy.graph.EventFactory;
import de.kirchrath.andy.graph.converter.ElementSnapshotConverter;
import de.kirchrath.andy.graph.config.TestcontainersConfig;
import de.kirchrath.andy.graph.data.entity.EdgeKind;
import de.kirchrath.andy.graph.data.entity.GraphEdge;
import de.kirchrath.andy.graph.data.entity.LifeArea;
import de.kirchrath.andy.graph.data.entity.NodeKind;
import de.kirchrath.andy.graph.data.repository.GraphEdgeRepository;
import de.kirchrath.andy.graph.data.repository.GraphNodeRepository;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class GraphProjectionIntegrationTest {

    private final EventFactory events = new EventFactory();

    @Autowired
    private GraphProjectionApplicationService service;

    @Autowired
    private GraphNodeRepository nodes;

    @Autowired
    private GraphEdgeRepository edges;

    @Autowired
    private ElementSnapshotConverter converter;

    @BeforeEach
    void setUp() {
        edges.deleteAll();
        nodes.deleteAll();
    }

    @Test
    void thatATaskShouldResultIntoANodeWithEdgesToItsProjectItsTagsAndItsDay() {
        // given
        var id = UUID.randomUUID();
        var project = UUID.randomUUID();

        // when
        service.process(events.task(id, 0, "WORK", "Pay the bill", "OPEN", "2026-12-01T23:30:00Z", project, "tax", "home", "tax"));

        // then
        var node = nodes.findById(id).orElseThrow();
        assertThat(node.kind()).isEqualTo(NodeKind.TASK);
        assertThat(node.area()).isEqualTo(LifeArea.WORK);
        assertThat(node.label()).isEqualTo("Pay the bill");
        assertThat(node.status()).isEqualTo("OPEN");
        assertThat(node.active()).isTrue();
        assertThat(node.day()).isEqualTo(LocalDate.of(2026, 12, 2));
        assertThat(node.changedDate().toInstant()).isEqualTo(OffsetDateTime.parse(EventFactory.MODIFIED).toInstant());
        var tax = converter.tagNodeId(LifeArea.WORK, "tax");
        var day = converter.dayNodeId(LifeArea.WORK, LocalDate.of(2026, 12, 2));
        assertThat(edges.findByFromId(id)).extracting(GraphEdge::toId, GraphEdge::kind).containsExactlyInAnyOrder(
                org.assertj.core.api.Assertions.tuple(project, EdgeKind.IN_PROJECT),
                org.assertj.core.api.Assertions.tuple(tax, EdgeKind.HAS_TAG),
                org.assertj.core.api.Assertions.tuple(converter.tagNodeId(LifeArea.WORK, "home"), EdgeKind.HAS_TAG),
                org.assertj.core.api.Assertions.tuple(day, EdgeKind.ON_DAY));
        assertThat(nodes.findById(tax).orElseThrow().kind()).isEqualTo(NodeKind.TAG);
        assertThat(nodes.findById(tax).orElseThrow().label()).isEqualTo("tax");
        assertThat(nodes.findById(day).orElseThrow().kind()).isEqualTo(NodeKind.DAY);
        assertThat(nodes.findById(day).orElseThrow().day()).isEqualTo(LocalDate.of(2026, 12, 2));
    }

    @Test
    void thatANewerVersionShouldReplaceTheEdgesAndRemoveHubsNobodyUsesAnymore() {
        // given
        var id = UUID.randomUUID();
        var other = UUID.randomUUID();
        service.process(events.task(id, 0, "WORK", "T", "OPEN", "2026-12-01T10:00:00Z", null, "shared", "mine"));
        service.process(events.task(other, 0, "WORK", "O", "OPEN", null, null, "shared"));

        // when
        service.process(events.task(id, 1, "WORK", "T2", "DONE", null, null, "shared"));

        // then
        var node = nodes.findById(id).orElseThrow();
        assertThat(node.label()).isEqualTo("T2");
        assertThat(node.active()).isFalse();
        assertThat(node.day()).isNull();
        assertThat(edges.findByFromId(id)).extracting(GraphEdge::toId)
                .containsExactly(converter.tagNodeId(LifeArea.WORK, "shared"));
        assertThat(nodes.existsById(converter.tagNodeId(LifeArea.WORK, "mine"))).isFalse();
        assertThat(nodes.existsById(converter.dayNodeId(LifeArea.WORK, LocalDate.of(2026, 12, 1)))).isFalse();
        assertThat(nodes.existsById(converter.tagNodeId(LifeArea.WORK, "shared"))).isTrue();

        // when
        service.process(events.task(id, 2, "WORK", "T3", "DONE", null, null));

        // then
        assertThat(edges.findByFromId(id)).isEmpty();
        assertThat(nodes.existsById(converter.tagNodeId(LifeArea.WORK, "shared"))).isTrue();
    }

    @Test
    void thatAnOlderOrEqualVersionShouldResultIntoAnUnchangedNode() {
        // given
        var id = UUID.randomUUID();
        service.process(events.task(id, 3, "WORK", "Current", "OPEN", null, null, "a"));

        // when
        service.process(events.task(id, 3, "WORK", "Same", "DONE", null, null));
        service.process(events.task(id, 2, "WORK", "Older", "DONE", null, null));

        // then
        assertThat(nodes.findById(id).orElseThrow().label()).isEqualTo("Current");
        assertThat(edges.findByFromId(id)).hasSize(1);
    }

    @Test
    void thatTheSameTagInTwoAreasShouldResultIntoTwoHubs() {
        // when
        service.process(events.note(UUID.randomUUID(), 0, "WORK", "N1", "ACTIVE", "2026-11-20T10:00:00Z", null, "same"));
        service.process(events.note(UUID.randomUUID(), 0, "PERSONAL", "N2", "ACTIVE", "2026-11-20T10:00:00Z", null, "same"));

        // then
        assertThat(nodes.existsById(converter.tagNodeId(LifeArea.WORK, "same"))).isTrue();
        assertThat(nodes.existsById(converter.tagNodeId(LifeArea.PERSONAL, "same"))).isTrue();
    }

    @Test
    void thatNotesAppointmentsAndAlertsShouldResultIntoNodesWithTheirDays() {
        // given
        var note = UUID.randomUUID();
        var appointment = UUID.randomUUID();
        var alert = UUID.randomUUID();

        // when
        service.process(events.note(note, 0, "PERSONAL", "Note", "ARCHIVED", "2026-11-20T10:00:00Z", null));
        service.process(events.appointment(appointment, 0, "PERSONAL", "Dentist", "SCHEDULED",
                "2026-12-01T09:00:00Z", "2026-12-01T10:00:00Z", false, null));
        service.process(events.alert(alert, 0, "PERSONAL", "Disk", "RESOLVED", "2026-11-21T10:00:00Z", null));

        // then
        assertThat(nodes.findById(note).orElseThrow().active()).isFalse();
        assertThat(nodes.findById(note).orElseThrow().day()).isEqualTo(LocalDate.of(2026, 11, 20));
        var dentist = nodes.findById(appointment).orElseThrow();
        assertThat(dentist.kind()).isEqualTo(NodeKind.APPOINTMENT);
        assertThat(dentist.until().toInstant()).isEqualTo(OffsetDateTime.parse("2026-12-01T10:00:00Z").toInstant());
        assertThat(nodes.findById(alert).orElseThrow().active()).isFalse();
        assertThat(edges.findByFromId(alert)).hasSize(1);
    }

    @Test
    void thatAnInvoiceAndAContractShouldResultIntoNodesWithTheirDays() {
        // given
        var invoice = UUID.randomUUID();
        var contract = UUID.randomUUID();

        // when
        service.process(events.invoice(invoice, 0, "PERSONAL", "Power Ltd", "PAID", "2026-11-20T10:00:00Z", null, "tax"));
        service.process(events.contract(contract, 0, "PERSONAL", "Mobile plan", "ACTIVE", "2026-12-01T10:00:00Z",
                null));

        // then
        var bill = nodes.findById(invoice).orElseThrow();
        assertThat(bill.kind()).isEqualTo(NodeKind.INVOICE);
        assertThat(bill.active()).isFalse();
        assertThat(bill.day()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(edges.findByFromId(invoice)).hasSize(2);
        var plan = nodes.findById(contract).orElseThrow();
        assertThat(plan.kind()).isEqualTo(NodeKind.CONTRACT);
        assertThat(plan.active()).isTrue();
        assertThat(edges.findByFromId(contract)).hasSize(1);
    }

    @Test
    void thatAShoppingItemShouldResultIntoANodeThatDisappearsWhenItIsRemoved() {
        // given
        var item = UUID.randomUUID();
        var project = UUID.randomUUID();
        service.process(events.project(project, 0, "PERSONAL", "Move", "ACTIVE"));

        // when
        service.process(events.shoppingItem(item, 0, "PERSONAL", "Milk", "OPEN", project));

        // then
        assertThat(nodes.findById(item).orElseThrow().kind()).isEqualTo(NodeKind.SHOPPING_ITEM);
        assertThat(nodes.findById(item).orElseThrow().active()).isTrue();
        assertThat(edges.findByFromId(item)).hasSize(2);

        // when
        service.process(events.shoppingItem(item, 1, "PERSONAL", "Milk", "BOUGHT", project));

        // then
        assertThat(nodes.findById(item).orElseThrow().active()).isFalse();

        // when
        service.process(events.shoppingItem(item, 2, "PERSONAL", "Milk", "REMOVED", project));

        // then
        assertThat(nodes.findById(item)).isEmpty();
        assertThat(edges.findByFromId(item)).isEmpty();
    }

    @Test
    void thatAProjectShouldResultIntoANodeAndARejectedOneIntoNoNodeAndNoEdges() {
        // given
        var project = UUID.randomUUID();
        var task = UUID.randomUUID();
        service.process(events.project(project, 0, "PERSONAL", "Move", "ACTIVE"));
        service.process(events.task(task, 0, "PERSONAL", "Box", "OPEN", null, project));
        assertThat(nodes.findById(project).orElseThrow().active()).isTrue();
        assertThat(nodes.findById(project).orElseThrow().day()).isNull();

        // when
        service.process(events.project(project, 1, "PERSONAL", "Move", "REJECTED"));
        service.process(events.project(UUID.randomUUID(), 0, "PERSONAL", "Never there", "REJECTED"));

        // then
        assertThat(nodes.existsById(project)).isFalse();
        assertThat(edges.findByToIdAndKind(project, EdgeKind.IN_PROJECT)).isEmpty();
        assertThat(nodes.existsById(task)).isTrue();
    }

    @Test
    void thatAProjectThatIsRejectedBeforeItsNodeExistedShouldResultIntoNothing() {
        // when
        service.process(events.project(UUID.randomUUID(), 5, "WORK", "Ghost", "REJECTED"));

        // then
        assertThat(nodes.count()).isZero();
    }
}
