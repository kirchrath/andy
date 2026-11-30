package de.kirchrath.andy.graph.inbound;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import de.kirchrath.andy.graph.EventFactory;
import de.kirchrath.andy.graph.config.TestcontainersConfig;
import de.kirchrath.andy.graph.data.repository.GraphEdgeRepository;
import de.kirchrath.andy.graph.data.repository.GraphNodeRepository;
import de.kirchrath.andy.graph.services.GraphProjectionApplicationService;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class GraphControllerTest {

    private final EventFactory events = new EventFactory();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GraphProjectionApplicationService service;

    @Autowired
    private GraphNodeRepository nodes;

    @Autowired
    private GraphEdgeRepository edges;

    private final UUID project = UUID.randomUUID();
    private final UUID openTask = UUID.randomUUID();
    private final UUID doneTask = UUID.randomUUID();
    private final UUID workNote = UUID.randomUUID();
    private final UUID undatedTask = UUID.randomUUID();
    private final UUID upcoming = UUID.randomUUID();
    private final UUID past = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        edges.deleteAll();
        nodes.deleteAll();
        var soon = OffsetDateTime.now().plusDays(1).withNano(0);
        var before = OffsetDateTime.now().minusDays(1).withNano(0);
        service.process(events.project(project, 0, "PERSONAL", "Move", "ACTIVE"));
        service.process(events.task(openTask, 0, "PERSONAL", "Open", "OPEN", "2026-12-01T10:00:00Z", project, "tax"));
        service.process(events.task(doneTask, 0, "PERSONAL", "Done", "DONE", "2026-12-15T10:00:00Z", null, "tax", "home"));
        service.process(events.task(undatedTask, 0, "PERSONAL", "Undated", "OPEN", null, null));
        service.process(events.note(workNote, 0, "WORK", "Work note", "ACTIVE", "2026-11-20T10:00:00Z", null, "tax"));
        service.process(events.appointment(upcoming, 0, "PERSONAL", "Upcoming", "SCHEDULED",
                soon.toString(), soon.plusHours(1).toString(), false, null));
        service.process(events.appointment(past, 0, "PERSONAL", "Past", "SCHEDULED",
                before.toString(), before.plusHours(1).toString(), false, null));
    }

    private ResultActions graph(String query) throws Exception {
        return mockMvc.perform(get("/graph" + query).with(jwt()));
    }

    @Test
    void thatTheGraphWithoutFiltersShouldResultIntoCurrentElementsWithTheirProjectTagsAndDays() throws Exception {
        graph("")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes[?(@.kind == 'TASK')].label").value(containsInAnyOrder("Open", "Undated")))
                .andExpect(jsonPath("$.nodes[?(@.kind == 'NOTE')].label").value(containsInAnyOrder("Work note")))
                .andExpect(jsonPath("$.nodes[?(@.kind == 'APPOINTMENT')].label").value(containsInAnyOrder("Upcoming")))
                .andExpect(jsonPath("$.nodes[?(@.kind == 'PROJECT')].label").value(containsInAnyOrder("Move")))
                .andExpect(jsonPath("$.nodes[?(@.kind == 'TAG')].label").value(containsInAnyOrder("tax", "tax")))
                .andExpect(jsonPath("$.nodes[?(@.kind == 'DAY')]").isNotEmpty())
                .andExpect(jsonPath("$.truncated").value(false))
                .andExpect(jsonPath("$.matchingElements").value(5))
                .andExpect(jsonPath("$.shownElements").value(5))
                .andExpect(jsonPath("$.edges[?(@.kind == 'IN_PROJECT' && @.source == '" + openTask + "' && @.target == '"
                        + project + "')]").isNotEmpty());
    }

    @Test
    void thatAllShouldResultIntoDoneAndPastElementsToo() throws Exception {
        graph("?all=true")
                .andExpect(jsonPath("$.nodes[?(@.kind == 'TASK')].label")
                        .value(containsInAnyOrder("Open", "Done", "Undated")))
                .andExpect(jsonPath("$.nodes[?(@.kind == 'APPOINTMENT')].label")
                        .value(containsInAnyOrder("Upcoming", "Past")));
    }

    @Test
    void thatAnAreaShouldResultIntoItsElementsAndHubsOnly() throws Exception {
        graph("?area=WORK")
                .andExpect(jsonPath("$.nodes[?(@.area == 'PERSONAL')]").isEmpty())
                .andExpect(jsonPath("$.nodes[?(@.kind == 'NOTE')]", hasSize(1)))
                .andExpect(jsonPath("$.matchingElements").value(1));
    }

    @Test
    void thatKindsShouldResultIntoThoseElementsAndTheAskedHubsOnly() throws Exception {
        graph("?kind=TASK&kind=TAG")
                .andExpect(jsonPath("$.nodes[?(@.kind == 'TASK')]", hasSize(2)))
                .andExpect(jsonPath("$.nodes[?(@.kind == 'TAG')]", hasSize(1)))
                .andExpect(jsonPath("$.nodes[?(@.kind == 'DAY' || @.kind == 'PROJECT' || @.kind == 'NOTE')]").isEmpty());
        graph("?kind=TAG").andExpect(jsonPath("$.nodes").isEmpty()).andExpect(jsonPath("$.matchingElements").value(0));
    }

    @Test
    void thatAProjectShouldResultIntoItsElementsAndTheProject() throws Exception {
        graph("?project=" + project + "&all=true")
                .andExpect(jsonPath("$.nodes[?(@.kind == 'TASK')].label").value(containsInAnyOrder("Open")))
                .andExpect(jsonPath("$.nodes[?(@.kind == 'PROJECT')].label").value(containsInAnyOrder("Move")))
                .andExpect(jsonPath("$.matchingElements").value(2));
    }

    @Test
    void thatATagShouldResultIntoTheElementsWithTheTagInTheSelectedAreas() throws Exception {
        graph("?tag=tax&all=true&area=PERSONAL")
                .andExpect(jsonPath("$.nodes[?(@.kind == 'TASK')].label").value(containsInAnyOrder("Open", "Done")))
                .andExpect(jsonPath("$.nodes[?(@.kind == 'NOTE')]").isEmpty());
        graph("?tag=tax&all=true")
                .andExpect(jsonPath("$.matchingElements").value(3));
        graph("?tag=unknown").andExpect(jsonPath("$.nodes").isEmpty());
    }

    @Test
    void thatAProjectAndATagTogetherShouldResultIntoTheElementsOfBoth() throws Exception {
        graph("?project=" + project + "&tag=tax")
                .andExpect(jsonPath("$.nodes[?(@.kind == 'TASK')].label").value(containsInAnyOrder("Open")))
                .andExpect(jsonPath("$.matchingElements").value(1));
        graph("?project=" + project + "&tag=home&all=true").andExpect(jsonPath("$.nodes").isEmpty());
    }

    @Test
    void thatAPeriodShouldResultIntoDatedElementsInTheRangeAndAllUndatedOnes() throws Exception {
        graph("?all=true&from=2026-12-10&to=2026-12-20&kind=TASK")
                .andExpect(jsonPath("$.nodes[?(@.kind == 'TASK')].label").value(containsInAnyOrder("Done", "Undated")));
        graph("?all=true&from=2026-12-10&kind=TASK")
                .andExpect(jsonPath("$.nodes[?(@.kind == 'TASK')].label").value(containsInAnyOrder("Done", "Undated")));
        graph("?all=true&to=2026-12-05&kind=TASK")
                .andExpect(jsonPath("$.nodes[?(@.kind == 'TASK')].label").value(containsInAnyOrder("Open", "Undated")));
    }

    @Test
    void thatALimitShouldResultIntoTheNewestElementsAndATruncatedGraph() throws Exception {
        // given: 101 tasks, the first one changed last a long time ago
        for (var index = 0; index < 101; index++) {
            var modified = OffsetDateTime.parse("2026-11-01T00:00:00Z").plusMinutes(index).toString();
            service.process(events.modifiedAt(modified)
                    .task(UUID.randomUUID(), 0, "WORK", "T" + index, "OPEN", null, null));
        }

        // when / then
        graph("?limit=100&kind=TASK&area=WORK")
                .andExpect(jsonPath("$.nodes", hasSize(100)))
                .andExpect(jsonPath("$.nodes[?(@.label == 'T0')]").isEmpty())
                .andExpect(jsonPath("$.nodes[?(@.label == 'T100')]", hasSize(1)))
                .andExpect(jsonPath("$.truncated").value(true))
                .andExpect(jsonPath("$.matchingElements").value(101))
                .andExpect(jsonPath("$.shownElements").value(100));
    }

    @Test
    void thatAProjectThatIsAlsoAnElementOfTheListShouldBeShownOnce() throws Exception {
        // given: the task is newer than its project, so the project comes in as its project first
        var olderProject = UUID.randomUUID();
        service.process(events.modifiedAt("2026-01-01T00:00:00Z")
                .project(olderProject, 0, "WORK", "Older project", "ACTIVE"));
        service.process(events.modifiedAt("2026-02-01T00:00:00Z")
                .task(UUID.randomUUID(), 0, "WORK", "In older project", "OPEN", null, olderProject));

        // when / then
        graph("?area=WORK&kind=TASK&kind=PROJECT")
                .andExpect(jsonPath("$.nodes[?(@.label == 'Older project')]", hasSize(1)))
                .andExpect(jsonPath("$.nodes", hasSize(2)))
                .andExpect(jsonPath("$.edges", hasSize(1)))
                .andExpect(jsonPath("$.matchingElements").value(2));
    }

    @Test
    void thatALimitBelowTheNodesNeededShouldResultIntoFewerElementsAndTruncated() throws Exception {
        // given: 150 notes, each with its own tag and day, so every element brings two more nodes
        for (var index = 0; index < 150; index++) {
            service.process(events.note(UUID.randomUUID(), 0, "WORK", "N" + index, "ACTIVE",
                    "2026-10-" + String.format("%02d", 1 + index % 28) + "T10:00:00Z", null, "tag" + index));
        }

        // when / then
        graph("?area=WORK&kind=NOTE&kind=TAG&kind=DAY&limit=100")
                .andExpect(jsonPath("$.truncated").value(true))
                .andExpect(jsonPath("$.matchingElements").value(151))
                .andExpect(jsonPath("$.nodes", hasSize(org.hamcrest.Matchers.lessThanOrEqualTo(100))));
    }

    @Test
    void thatALimitOutsideTheAllowedRangeShouldResultIntoABadRequest() throws Exception {
        graph("?limit=99").andExpect(status().isBadRequest());
        graph("?limit=100001").andExpect(status().isBadRequest());
        graph("?limit=100").andExpect(status().isOk());
        graph("?limit=100000").andExpect(status().isOk());
    }

    @Test
    void thatARequestWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        mockMvc.perform(get("/graph")).andExpect(status().isUnauthorized());
    }
}
