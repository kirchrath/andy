package de.kirchrath.andy.ask.converter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.ask.EventFactory;
import de.kirchrath.andy.ask.data.entity.ElementKind;
import de.kirchrath.andy.ask.data.entity.LifeArea;

class ElementSnapshotConverterTest {

    private final EventFactory events = new EventFactory();
    private final ElementSnapshotConverter converter = new ElementSnapshotConverter();

    @Test
    void givenATask_whenConverting_thenItIsActiveWhileOpenAndKeepsDueDateTextProjectAndTags() {
        // given
        var id = UUID.randomUUID();
        var project = UUID.randomUUID();

        // when
        var open = converter.fromTask(events.task(id, 2, "WORK", "Pay", "OPEN", "2026-12-01T23:30:00Z", project, "a", "b", "a"));
        var done = converter.fromTask(events.task(id, 3, "WORK", "Pay", "DONE", null, null));

        // then
        var element = open.element();
        assertThat(open.kind()).isEqualTo(ElementKind.TASK);
        assertThat(element.area()).isEqualTo(LifeArea.WORK);
        assertThat(element.title()).isEqualTo("Pay");
        assertThat(element.body()).isEqualTo("Details");
        assertThat(element.active()).isTrue();
        assertThat(element.dueDate().toInstant()).isEqualTo(OffsetDateTime.parse("2026-12-01T23:30:00Z").toInstant());
        assertThat(element.projectId()).isEqualTo(project);
        assertThat(open.tags()).containsExactly("a", "b");
        assertThat(open.version()).isEqualTo(2);
        assertThat(open.changedDate()).isEqualTo(OffsetDateTime.parse(EventFactory.MODIFIED));
        assertThat(element.createdDate()).isEqualTo(OffsetDateTime.parse(EventFactory.CREATED));
        assertThat(open.rejected()).isFalse();
        assertThat(done.element().active()).isFalse();
        assertThat(done.element().dueDate()).isNull();
        assertThat(done.element().status()).isEqualTo("DONE");
    }

    @Test
    void givenItemsToBuy_whenConverting_thenTheAmountCategoryAndNoteAreTheTextAndOnlyOpenOnesAreCurrent() {
        // when
        var full = converter.fromShoppingItem(
                events.shoppingItem(UUID.randomUUID(), 0, "PERSONAL", "Milk", "OPEN", "2.50", "l", "Dairy", "organic"));
        var unitOnly = converter.fromShoppingItem(
                events.shoppingItem(UUID.randomUUID(), 0, "PERSONAL", "Salt", "BOUGHT", null, "pack", null, null));
        var quantityOnly = converter.fromShoppingItem(
                events.shoppingItem(UUID.randomUUID(), 0, "PERSONAL", "Eggs", "OPEN", "6", null, null, null));
        var bare = converter.fromShoppingItem(
                events.shoppingItem(UUID.randomUUID(), 0, "PERSONAL", "Bread", "REMOVED", null, null, null, null));

        // then
        assertThat(full.kind()).isEqualTo(ElementKind.SHOPPING_ITEM);
        assertThat(full.element().title()).isEqualTo("Milk");
        assertThat(full.element().body()).isEqualTo("quantity: 2.5 l; category: Dairy; note: organic");
        assertThat(full.element().active()).isTrue();
        assertThat(full.element().tags()).isEmpty();
        assertThat(full.rejected()).isFalse();
        assertThat(unitOnly.element().body()).isEqualTo("unit: pack");
        assertThat(unitOnly.element().active()).isFalse();
        assertThat(quantityOnly.element().body()).isEqualTo("quantity: 6");
        assertThat(bare.element().body()).isNull();
        assertThat(bare.rejected()).isTrue();
    }

    @Test
    void givenNotesAndAlerts_whenConverting_thenTheStatusDecidesWhetherTheyAreCurrent() {
        // given
        var created = "2026-11-30T23:30:00Z";

        // when
        var note = converter.fromNote(events.note(UUID.randomUUID(), 0, "PERSONAL", "N", "ACTIVE", created, null));
        var archived = converter.fromNote(events.note(UUID.randomUUID(), 0, "PERSONAL", "N", "ARCHIVED", created, null));
        var alert = converter.fromAlert(events.alert(UUID.randomUUID(), 0, "PERSONAL", "A", "ACKNOWLEDGED", created, null));
        var resolved = converter.fromAlert(events.alert(UUID.randomUUID(), 0, "PERSONAL", "A", "RESOLVED", created, null));

        // then
        assertThat(note.kind()).isEqualTo(ElementKind.NOTE);
        assertThat(note.element().body()).isEqualTo("S");
        assertThat(note.element().active()).isTrue();
        assertThat(archived.element().active()).isFalse();
        assertThat(alert.kind()).isEqualTo(ElementKind.ALERT);
        assertThat(alert.element().body()).isEqualTo("M");
        assertThat(alert.element().active()).isTrue();
        assertThat(resolved.element().active()).isFalse();
    }

    @Test
    void givenAppointments_whenConverting_thenTheyEndAtTheirEndOrTheEndOfTheDayOrTheirStart() {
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
        assertThat(timed.kind()).isEqualTo(ElementKind.APPOINTMENT);
        assertThat(timed.element().startDate().toInstant()).isEqualTo(OffsetDateTime.parse("2026-12-01T10:00:00Z").toInstant());
        assertThat(timed.element().endDate().toInstant()).isEqualTo(OffsetDateTime.parse("2026-12-01T11:00:00Z").toInstant());
        assertThat(timed.element().location()).isEqualTo("Office");
        assertThat(timed.element().body()).isEqualTo("Agenda");
        assertThat(timed.element().active()).isTrue();
        assertThat(timed.element().allDay()).isFalse();
        assertThat(withoutEnd.element().endDate().toInstant()).isEqualTo(OffsetDateTime.parse("2026-12-01T10:00:00Z").toInstant());
        assertThat(allDay.element().endDate().toInstant()).isEqualTo(OffsetDateTime.parse("2026-12-02T00:00:00Z").toInstant());
        assertThat(allDay.element().allDay()).isTrue();
        assertThat(allDay.element().active()).isFalse();
    }

    @Test
    void givenProjects_whenConverting_thenOnlyActiveOnesAreCurrentAndRejectedOnesAreMarked() {
        // when
        var active = converter.fromProject(events.project(UUID.randomUUID(), 0, "PERSONAL", "Move", "ACTIVE"));
        var rejected = converter.fromProject(events.project(UUID.randomUUID(), 0, "PERSONAL", "Move", "REJECTED"));

        // then
        assertThat(active.kind()).isEqualTo(ElementKind.PROJECT);
        assertThat(active.element().title()).isEqualTo("Move");
        assertThat(active.element().body()).isEqualTo("Plan");
        assertThat(active.element().active()).isTrue();
        assertThat(active.tags()).isEmpty();
        assertThat(active.rejected()).isFalse();
        assertThat(rejected.element().active()).isFalse();
        assertThat(rejected.rejected()).isTrue();
    }
}
