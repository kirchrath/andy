package de.kirchrath.andy.graph.converter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.graph.EventFactory;
import de.kirchrath.andy.graph.config.GraphProperties;
import de.kirchrath.andy.graph.data.entity.LifeArea;
import de.kirchrath.andy.graph.data.entity.NodeKind;

class ElementSnapshotConverterTest {

    private final EventFactory events = new EventFactory();
    private final ElementSnapshotConverter converter =
            new ElementSnapshotConverter(new GraphProperties(ZoneId.of("Europe/Berlin")));

    @Test
    void thatATaskShouldResultIntoItsDayInTheConfiguredZoneAndBeActiveWhileOpen() {
        // given
        var id = UUID.randomUUID();
        var project = UUID.randomUUID();

        // when
        var open = converter.fromTask(events.task(id, 2, "WORK", "Pay", "OPEN", "2026-12-01T23:30:00Z", project, "a", "b"));
        var done = converter.fromTask(events.task(id, 3, "WORK", "Pay", "DONE", null, null));

        // then
        assertThat(open.kind()).isEqualTo(NodeKind.TASK);
        assertThat(open.area()).isEqualTo(LifeArea.WORK);
        assertThat(open.label()).isEqualTo("Pay");
        assertThat(open.active()).isTrue();
        assertThat(open.day()).isEqualTo(LocalDate.of(2026, 12, 2));
        assertThat(open.projectId()).isEqualTo(project);
        assertThat(open.tags()).containsExactly("a", "b");
        assertThat(open.version()).isEqualTo(2);
        assertThat(open.changedDate()).isEqualTo(OffsetDateTime.parse(EventFactory.MODIFIED));
        assertThat(done.active()).isFalse();
        assertThat(done.day()).isNull();
        assertThat(done.status()).isEqualTo("DONE");
    }

    @Test
    void thatANoteAndAnAlertShouldResultIntoTheDayOfTheirCreation() {
        // given
        var created = "2026-11-30T23:30:00Z";

        // when
        var note = converter.fromNote(events.note(UUID.randomUUID(), 0, "PERSONAL", "N", "ACTIVE", created, null));
        var archived = converter.fromNote(events.note(UUID.randomUUID(), 0, "PERSONAL", "N", "ARCHIVED", created, null));
        var alert = converter.fromAlert(events.alert(UUID.randomUUID(), 0, "PERSONAL", "A", "ACKNOWLEDGED", created, null));
        var resolved = converter.fromAlert(events.alert(UUID.randomUUID(), 0, "PERSONAL", "A", "RESOLVED", created, null));

        // then
        assertThat(note.day()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(note.kind()).isEqualTo(NodeKind.NOTE);
        assertThat(note.active()).isTrue();
        assertThat(archived.active()).isFalse();
        assertThat(alert.day()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(alert.kind()).isEqualTo(NodeKind.ALERT);
        assertThat(alert.active()).isTrue();
        assertThat(resolved.active()).isFalse();
    }

    @Test
    void thatAnInvoiceShouldResultIntoItsDueDayAndOnlyBeActiveWhileItIsOpen() {
        // given
        var project = UUID.randomUUID();

        // when
        var open = converter.fromInvoice(events.invoice(UUID.randomUUID(), 1, "WORK", "Power Ltd", "OPEN",
                "2026-12-01T23:30:00Z", project, "tax"));
        var paid = converter.fromInvoice(events.invoice(UUID.randomUUID(), 2, "WORK", "Power Ltd", "PAID", null, null));

        // then
        assertThat(open.kind()).isEqualTo(NodeKind.INVOICE);
        assertThat(open.label()).isEqualTo("Power Ltd");
        assertThat(open.area()).isEqualTo(LifeArea.WORK);
        assertThat(open.day()).isEqualTo(LocalDate.of(2026, 12, 2));
        assertThat(open.active()).isTrue();
        assertThat(open.projectId()).isEqualTo(project);
        assertThat(open.tags()).containsExactly("tax");
        assertThat(paid.active()).isFalse();
        assertThat(paid.day()).isNull();
        assertThat(paid.status()).isEqualTo("PAID");
    }

    @Test
    void thatAContractShouldResultIntoItsDeadlineDayAndOnlyBeActiveWhileItRuns() {
        // given
        var project = UUID.randomUUID();

        // when
        var active = converter.fromContract(events.contract(UUID.randomUUID(), 1, "PERSONAL", "Mobile plan", "ACTIVE",
                "2026-09-30T22:30:00Z", project, "phone"));
        var ended = converter.fromContract(events.contract(UUID.randomUUID(), 2, "PERSONAL", "Mobile plan", "ENDED",
                null, null));

        // then
        assertThat(active.kind()).isEqualTo(NodeKind.CONTRACT);
        assertThat(active.label()).isEqualTo("Mobile plan");
        assertThat(active.day()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(active.active()).isTrue();
        assertThat(active.projectId()).isEqualTo(project);
        assertThat(active.tags()).containsExactly("phone");
        assertThat(ended.active()).isFalse();
        assertThat(ended.day()).isNull();
        assertThat(ended.status()).isEqualTo("ENDED");
    }

    @Test
    void thatAShoppingItemShouldResultIntoItsCreationDayAndOnlyBeActiveWhileItIsOpenAndGoneWhenRemoved() {
        // given
        var project = UUID.randomUUID();

        // when
        var open = converter.fromShoppingItem(events.shoppingItem(UUID.randomUUID(), 1, "PERSONAL", "Milk", "OPEN", project));
        var bought = converter.fromShoppingItem(events.shoppingItem(UUID.randomUUID(), 2, "PERSONAL", "Milk", "BOUGHT", null));
        var removed = converter.fromShoppingItem(events.shoppingItem(UUID.randomUUID(), 3, "PERSONAL", "Milk", "REMOVED", null));

        // then
        assertThat(open.kind()).isEqualTo(NodeKind.SHOPPING_ITEM);
        assertThat(open.label()).isEqualTo("Milk");
        assertThat(open.day()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(open.active()).isTrue();
        assertThat(open.rejected()).isFalse();
        assertThat(open.projectId()).isEqualTo(project);
        assertThat(open.tags()).isEmpty();
        assertThat(bought.active()).isFalse();
        assertThat(bought.rejected()).isFalse();
        assertThat(removed.rejected()).isTrue();
    }

    @Test
    void thatAnAppointmentShouldResultIntoItsBeginningDayAndItsEnd() {
        // given
        var id = UUID.randomUUID();

        // when
        var timed = converter.fromAppointment(events.appointment(id, 0, "WORK", "T", "SCHEDULED",
                "2026-12-01T10:00:00Z", "2026-12-01T11:00:00Z", false, null));
        var withoutEnd = converter.fromAppointment(events.appointment(id, 0, "WORK", "T", "SCHEDULED",
                "2026-12-01T10:00:00Z", null, false, null));
        var allDay = converter.fromAppointment(events.appointment(id, 0, "WORK", "T", "CANCELLED",
                "2026-12-01T00:00:00Z", null, true, null));

        // then
        assertThat(timed.kind()).isEqualTo(NodeKind.APPOINTMENT);
        assertThat(timed.day()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(timed.until()).isEqualTo(OffsetDateTime.parse("2026-12-01T11:00:00Z"));
        assertThat(timed.active()).isTrue();
        assertThat(withoutEnd.until()).isEqualTo(OffsetDateTime.parse("2026-12-01T10:00:00Z"));
        assertThat(allDay.until()).isEqualTo(OffsetDateTime.parse("2026-12-02T00:00:00Z"));
        assertThat(allDay.active()).isFalse();
    }

    @Test
    void thatAProjectShouldResultIntoActiveWhileActiveAndRejectedWhenRejected() {
        // given
        var id = UUID.randomUUID();

        // when
        var active = converter.fromProject(events.project(id, 1, "PERSONAL", "Move", "ACTIVE"));
        var archived = converter.fromProject(events.project(id, 2, "PERSONAL", "Move", "ARCHIVED"));
        var rejected = converter.fromProject(events.project(id, 3, "PERSONAL", "Move", "REJECTED"));

        // then
        assertThat(active.kind()).isEqualTo(NodeKind.PROJECT);
        assertThat(active.active()).isTrue();
        assertThat(active.rejected()).isFalse();
        assertThat(active.day()).isNull();
        assertThat(active.tags()).isEmpty();
        assertThat(archived.active()).isFalse();
        assertThat(rejected.rejected()).isTrue();
    }

    @Test
    void thatHubIdsShouldBeStableAndDifferPerAreaAndName() {
        // then
        assertThat(converter.tagNodeId(LifeArea.WORK, "tax")).isEqualTo(converter.tagNodeId(LifeArea.WORK, "tax"));
        assertThat(converter.tagNodeId(LifeArea.WORK, "tax")).isNotEqualTo(converter.tagNodeId(LifeArea.PERSONAL, "tax"));
        assertThat(converter.tagNodeId(LifeArea.WORK, "tax")).isNotEqualTo(converter.tagNodeId(LifeArea.WORK, "home"));
        assertThat(converter.dayNodeId(LifeArea.WORK, LocalDate.of(2026, 12, 1)))
                .isNotEqualTo(converter.dayNodeId(LifeArea.WORK, LocalDate.of(2026, 12, 2)))
                .isNotEqualTo(converter.tagNodeId(LifeArea.WORK, "2026-12-01"));
    }
}
