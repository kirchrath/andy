package de.kirchrath.andy.ask.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import de.kirchrath.andy.ask.EventFactory;
import de.kirchrath.andy.ask.config.TestcontainersConfig;
import de.kirchrath.andy.ask.data.entity.ElementKind;
import de.kirchrath.andy.ask.data.entity.LifeArea;
import de.kirchrath.andy.ask.data.repository.AskElementRepository;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class AskProjectionIntegrationTest {

    private final EventFactory events = new EventFactory();

    @Autowired
    private AskProjectionApplicationService service;

    @Autowired
    private AskElementRepository elements;

    @BeforeEach
    void setUp() {
        elements.deleteAll();
    }

    @Test
    void givenATaskEvent_whenProcessing_thenTheElementIsStoredWithItsFields() {
        // given
        var id = UUID.randomUUID();
        var project = UUID.randomUUID();

        // when
        service.process(events.task(id, 0, "WORK", "Pay the bill", "OPEN", "2026-12-01T23:30:00Z", project, "tax", "home", "tax"));

        // then
        var element = elements.findById(id).orElseThrow();
        assertThat(element.kind()).isEqualTo(ElementKind.TASK);
        assertThat(element.area()).isEqualTo(LifeArea.WORK);
        assertThat(element.title()).isEqualTo("Pay the bill");
        assertThat(element.body()).isEqualTo("Details");
        assertThat(element.status()).isEqualTo("OPEN");
        assertThat(element.active()).isTrue();
        assertThat(element.dueDate().toInstant()).isEqualTo(OffsetDateTime.parse("2026-12-01T23:30:00Z").toInstant());
        assertThat(element.projectId()).isEqualTo(project);
        assertThat(element.tags()).containsExactly("tax", "home");
        assertThat(element.changedDate().toInstant()).isEqualTo(OffsetDateTime.parse(EventFactory.MODIFIED).toInstant());
    }

    @Test
    void givenANewerVersion_whenProcessing_thenTheElementIsReplaced() {
        // given
        var id = UUID.randomUUID();
        service.process(events.task(id, 0, "WORK", "T", "OPEN", "2026-12-01T10:00:00Z", null, "mine"));

        // when
        service.process(events.task(id, 1, "WORK", "T2", "DONE", null, null, "shared"));

        // then
        var element = elements.findById(id).orElseThrow();
        assertThat(element.title()).isEqualTo("T2");
        assertThat(element.active()).isFalse();
        assertThat(element.dueDate()).isNull();
        assertThat(element.tags()).containsExactly("shared");
        assertThat(elements.count()).isEqualTo(1);
    }

    @Test
    void givenAnOlderOrEqualVersion_whenProcessing_thenTheElementStaysUnchanged() {
        // given
        var id = UUID.randomUUID();
        service.process(events.task(id, 3, "WORK", "Current", "OPEN", null, null, "a"));

        // when
        service.process(events.task(id, 3, "WORK", "Same", "DONE", null, null));
        service.process(events.task(id, 2, "WORK", "Older", "DONE", null, null));

        // then
        assertThat(elements.findById(id).orElseThrow().title()).isEqualTo("Current");
    }

    @Test
    void givenNotesAppointmentsAndAlerts_whenProcessing_thenEachKindIsStored() {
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
        assertThat(elements.findById(note).orElseThrow().active()).isFalse();
        var dentist = elements.findById(appointment).orElseThrow();
        assertThat(dentist.kind()).isEqualTo(ElementKind.APPOINTMENT);
        assertThat(dentist.location()).isEqualTo("Office");
        assertThat(dentist.endDate().toInstant()).isEqualTo(OffsetDateTime.parse("2026-12-01T10:00:00Z").toInstant());
        assertThat(elements.findById(alert).orElseThrow().kind()).isEqualTo(ElementKind.ALERT);
    }

    @Test
    void givenAnItemToBuy_whenItIsRemoved_thenItIsGone() {
        // given
        var item = UUID.randomUUID();

        // when
        service.process(events.shoppingItem(item, 0, "PERSONAL", "Milk", "OPEN", "2", "l", "Dairy", null));

        // then
        assertThat(elements.findById(item).orElseThrow().kind()).isEqualTo(ElementKind.SHOPPING_ITEM);

        // when
        service.process(events.shoppingItem(item, 1, "PERSONAL", "Milk", "REMOVED", "2", "l", "Dairy", null));

        // then
        assertThat(elements.findById(item)).isEmpty();
    }

    @Test
    void givenAProject_whenItIsRejected_thenItIsRemovedButItsElementsStay() {
        // given
        var project = UUID.randomUUID();
        var task = UUID.randomUUID();
        service.process(events.project(project, 0, "PERSONAL", "Move", "ACTIVE"));
        service.process(events.task(task, 0, "PERSONAL", "Box", "OPEN", null, project));
        assertThat(elements.findById(project).orElseThrow().active()).isTrue();

        // when
        service.process(events.project(project, 1, "PERSONAL", "Move", "REJECTED"));
        service.process(events.project(UUID.randomUUID(), 5, "PERSONAL", "Never there", "REJECTED"));

        // then
        assertThat(elements.existsById(project)).isFalse();
        assertThat(elements.existsById(task)).isTrue();
        assertThat(elements.count()).isEqualTo(1);
    }
}
