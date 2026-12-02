package de.kirchrath.andy.ask.data;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;

import de.kirchrath.andy.ask.config.TestcontainersConfig;
import de.kirchrath.andy.ask.data.entity.AskElement;
import de.kirchrath.andy.ask.data.entity.ElementKind;
import de.kirchrath.andy.ask.data.entity.ElementSort;
import de.kirchrath.andy.ask.data.entity.LifeArea;
import de.kirchrath.andy.ask.data.repository.AskElementQueryRepository;
import de.kirchrath.andy.ask.data.repository.AskElementRepository;
import de.kirchrath.andy.ask.data.query.ElementCriteria;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class AskElementQueryRepositoryTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-02T10:00:00Z");

    @Autowired
    private AskElementQueryRepository queries;

    @Autowired
    private AskElementRepository elements;

    @Autowired
    private JdbcAggregateTemplate template;

    private UUID project;
    private UUID openTask;
    private UUID doneTask;
    private UUID overAppointment;
    private UUID nextAppointment;
    private UUID note;
    private UUID otherArea;

    @BeforeEach
    void setUp() {
        elements.deleteAll();
        project = save(ElementKind.PROJECT, LifeArea.WORK, "Tax return", "All about 100% of taxes", true, null, null, null, null, List.of());
        openTask = save(ElementKind.TASK, LifeArea.WORK, "Call the adviser", "about the tax_return", true,
                NOW.plusDays(3), null, null, project, List.of("tax", "calls"));
        doneTask = save(ElementKind.TASK, LifeArea.WORK, "Old chore", null, false, NOW.minusDays(3), null, null, null, List.of("tax"));
        overAppointment = save(ElementKind.APPOINTMENT, LifeArea.WORK, "Past meeting", null, true, null, NOW.minusHours(2),
                NOW.minusHours(1), null, List.of());
        nextAppointment = save(ElementKind.APPOINTMENT, LifeArea.WORK, "Tax meeting", null, true, null, NOW.plusDays(1),
                NOW.plusDays(1).plusHours(1), project, List.of());
        note = save(ElementKind.NOTE, LifeArea.WORK, "Idea", "Remember the Tax", true, null, null, null, null, List.of("ideas"));
        otherArea = save(ElementKind.TASK, LifeArea.PERSONAL, "Private tax task", null, true, NOW.plusDays(1), null, null, null,
                List.of("tax"));
    }

    private UUID save(ElementKind kind, LifeArea area, String title, String body, boolean active, OffsetDateTime due,
            OffsetDateTime start, OffsetDateTime end, UUID projectId, List<String> tags) {
        var id = UUID.randomUUID();
        template.insert(new AskElement(id, kind, area, title, body, active ? "OPEN" : "DONE", active, due, start, end, false, null,
                projectId, tags, 1, NOW.minusDays(10), NOW.minusDays(title.length())));
        return id;
    }

    private static ElementCriteria criteria(List<ElementKind> kinds, List<String> words, String tag, UUID project,
            boolean currentOnly, OffsetDateTime from, OffsetDateTime until, ElementSort sort) {
        return new ElementCriteria(LifeArea.WORK, kinds, words, tag, project, currentOnly, NOW, from, until, sort, 50);
    }

    private List<UUID> ids(ElementCriteria criteria) {
        return queries.search(criteria).stream().map(hit -> hit.element().id()).toList();
    }

    @Test
    void givenCurrentOnly_whenSearching_thenDoneElementsAndAppointmentsThatAreOverAreLeftOutAndOtherAreasNeverShow() {
        // when
        var current = ids(criteria(List.of(), List.of(), null, null, true, null, null, ElementSort.CHANGED_DESC));
        var all = ids(criteria(List.of(), List.of(), null, null, false, null, null, ElementSort.CHANGED_DESC));

        // then
        assertThat(current).containsExactlyInAnyOrder(project, openTask, nextAppointment, note);
        assertThat(all).containsExactlyInAnyOrder(project, openTask, doneTask, overAppointment, nextAppointment, note)
                .doesNotContain(otherArea);
    }

    @Test
    void givenWordsAndTags_whenSearching_thenAllWordsMustMatchTitleTextOrTagIgnoringCaseAndWildcards() {
        // when
        var tax = ids(criteria(List.of(), List.of("TAX"), null, null, false, null, null, ElementSort.CHANGED_DESC));
        var taxAndCalls = ids(criteria(List.of(), List.of("tax", "calls"), null, null, false, null, null, ElementSort.CHANGED_DESC));
        var percent = ids(criteria(List.of(), List.of("100%"), null, null, false, null, null, ElementSort.CHANGED_DESC));
        var underscore = ids(criteria(List.of(), List.of("tax_return"), null, null, false, null, null, ElementSort.CHANGED_DESC));
        var wildcard = ids(criteria(List.of(), List.of("t_x"), null, null, false, null, null, ElementSort.CHANGED_DESC));
        var backslash = ids(criteria(List.of(), List.of("\\"), null, null, false, null, null, ElementSort.CHANGED_DESC));

        // then
        assertThat(tax).containsExactlyInAnyOrder(project, openTask, doneTask, nextAppointment, note);
        assertThat(taxAndCalls).containsExactly(openTask);
        assertThat(percent).containsExactly(project);
        assertThat(underscore).containsExactly(openTask);
        assertThat(wildcard).isEmpty();
        assertThat(backslash).isEmpty();
    }

    @Test
    void givenKindTagAndProject_whenSearching_thenTheyNarrowTheResult() {
        // when
        var tasks = ids(criteria(List.of(ElementKind.TASK), List.of(), null, null, false, null, null, ElementSort.CHANGED_DESC));
        var tagged = ids(criteria(List.of(), List.of(), "TAX", null, false, null, null, ElementSort.CHANGED_DESC));
        var ofProject = ids(criteria(List.of(), List.of(), null, project, false, null, null, ElementSort.CHANGED_DESC));
        var hits = queries.search(criteria(List.of(ElementKind.TASK), List.of("call"), null, null, true, null, null,
                ElementSort.CHANGED_DESC));

        // then
        assertThat(tasks).containsExactlyInAnyOrder(openTask, doneTask);
        assertThat(tagged).containsExactlyInAnyOrder(openTask, doneTask);
        assertThat(ofProject).containsExactlyInAnyOrder(project, openTask, nextAppointment);
        assertThat(hits).singleElement().satisfies(hit -> {
            assertThat(hit.projectName()).isEqualTo("Tax return");
            assertThat(hit.element().tags()).containsExactly("tax", "calls");
        });
    }

    @Test
    void givenADateRange_whenSearching_thenElementsAreMatchedByDueDateOverlapOrCreationAndUndatedOnesDropOut() {
        // given
        var from = NOW.plusHours(1);
        var until = NOW.plusDays(2);

        // when
        var inRange = ids(criteria(List.of(), List.of(), null, null, false, from, until, ElementSort.DATE_ASC));
        var fromOnly = ids(criteria(List.of(), List.of(), null, null, false, NOW.plusDays(2), null, ElementSort.DATE_ASC));
        var untilOnly = ids(criteria(List.of(), List.of(), null, null, false, null, NOW.minusDays(1), ElementSort.DATE_ASC));
        var overlapping = ids(criteria(List.of(ElementKind.APPOINTMENT), List.of(), null, null, false, NOW.minusMinutes(90),
                NOW.minusMinutes(30), ElementSort.DATE_ASC));

        // then
        assertThat(inRange).containsExactly(nextAppointment);
        assertThat(fromOnly).containsExactly(openTask);
        assertThat(untilOnly).containsExactlyInAnyOrder(doneTask, note);
        assertThat(overlapping).containsExactly(overAppointment);
    }

    @Test
    void givenSorts_whenSearching_thenTheOrderFollowsTheDateOrTheChange() {
        // when
        var byDate = ids(criteria(List.of(ElementKind.TASK, ElementKind.APPOINTMENT), List.of(), null, null, false, null, null,
                ElementSort.DATE_ASC));
        var byDateDesc = ids(criteria(List.of(ElementKind.TASK, ElementKind.APPOINTMENT), List.of(), null, null, false, null, null,
                ElementSort.DATE_DESC));
        var byChange = ids(criteria(List.of(ElementKind.TASK), List.of(), null, null, false, null, null, ElementSort.CHANGED_DESC));

        // then
        assertThat(byDate).containsExactly(doneTask, overAppointment, nextAppointment, openTask);
        assertThat(byDateDesc).containsExactly(openTask, nextAppointment, overAppointment, doneTask);
        assertThat(byChange).containsExactly(doneTask, openTask);
    }

    @Test
    void givenTheCriteria_whenCounting_thenTheTotalAndTheCountsPerKindMatch() {
        // when
        var criteria = criteria(List.of(), List.of("tax"), null, null, false, null, null, ElementSort.CHANGED_DESC);

        // then
        assertThat(queries.count(criteria)).isEqualTo(5);
        assertThat(queries.countByKind(criteria)).containsEntry(ElementKind.TASK, 2L).containsEntry(ElementKind.APPOINTMENT, 1L)
                .containsEntry(ElementKind.PROJECT, 1L).containsEntry(ElementKind.NOTE, 1L);
    }

    @Test
    void givenIds_whenFinding_thenOnlyElementsOfTheAreaAreFoundAndTagsAreCountedPerArea() {
        // when / then
        assertThat(queries.find(LifeArea.WORK, openTask)).get().extracting(hit -> hit.element().title()).isEqualTo("Call the adviser");
        assertThat(queries.find(LifeArea.WORK, otherArea)).isEmpty();
        assertThat(queries.tags(LifeArea.WORK, 10)).containsExactly("tax", "calls", "ideas");
        assertThat(queries.tags(LifeArea.WORK, 1)).containsExactly("tax");
        assertThat(queries.tags(LifeArea.PERSONAL, 10)).containsExactly("tax");
    }
}
