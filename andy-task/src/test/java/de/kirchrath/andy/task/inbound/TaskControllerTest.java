package de.kirchrath.andy.task.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.task.config.TestcontainersConfig;
import de.kirchrath.andy.task.data.entity.LifeArea;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.OriginSource;
import de.kirchrath.andy.task.data.repository.ProjectProjectionRepository;
import de.kirchrath.andy.task.data.entity.ProjectStatus;
import de.kirchrath.andy.task.data.entity.ProjectProjection;
import de.kirchrath.andy.task.data.entity.TaskPriority;
import de.kirchrath.andy.task.data.entity.TaskSource;
import de.kirchrath.andy.task.data.entity.TaskStatus;
import de.kirchrath.andy.task.data.entity.TaskTag;
import de.kirchrath.andy.task.data.repository.CoreTaskProjectionRepository;
import de.kirchrath.andy.task.data.repository.TaskRepository;
import de.kirchrath.andy.task.data.repository.TaskTagRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class TaskControllerTest {

    private static final OffsetDateTime DUE_DATE = OffsetDateTime.parse("2026-11-30T12:00:00+01:00");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskTagRepository taskTagRepository;

    @Autowired
    private JdbcAggregateTemplate aggregateTemplate;

    @Autowired
    private CoreTaskProjectionRepository projectionRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @BeforeEach
    void setUp() {
        projectProjectionRepository.deleteAll();
        taskTagRepository.deleteAll();
        taskRepository.deleteAll();
        projectionRepository.deleteAll();
    }

    @Test
    void thatListingTasksShouldResultIntoDueTasksFirstAndTasksWithoutDueDateLast() throws Exception {
        // given
        var withoutDueDate = save("Without due date", null, TaskStatus.OPEN);
        var later = save("Later", DUE_DATE.plusDays(1), TaskStatus.DONE);
        var sooner = save("Sooner", DUE_DATE, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(get("/tasks").param("page", "0").param("size", "10").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(
                        sooner.id().toString(), later.id().toString(), withoutDueDate.id().toString())))
                .andExpect(jsonPath("$.items[0].title").value("Sooner"))
                .andExpect(jsonPath("$.items[0].area").value("PERSONAL"))
                .andExpect(jsonPath("$.items[0].priority").value("NORMAL"))
                .andExpect(jsonPath("$.items[0].status").value("OPEN"))
                .andExpect(jsonPath("$.items[0].edited").value(false))
                .andExpect(jsonPath("$.items[2].dueDate").doesNotExist())
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.totalCount").value(3));
    }

    @Test
    void thatListingTheSecondPageShouldResultIntoTheRemainingTasks() throws Exception {
        // given
        var first = save("First", DUE_DATE, TaskStatus.OPEN);
        var second = save("Second", DUE_DATE.plusDays(1), TaskStatus.OPEN);
        var third = save("Third", null, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(get("/tasks").param("page", "1").param("size", "2").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(third.id().toString())))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.totalCount").value(3));
        mockMvc.perform(get("/tasks").param("page", "0").param("size", "2").with(jwt()))
                .andExpect(jsonPath("$.items[*].id").value(contains(first.id().toString(), second.id().toString())));
    }

    @Test
    void thatListingTasksByStatusShouldResultIntoTheMatchingTasksOnly() throws Exception {
        // given
        save("Open", DUE_DATE, TaskStatus.OPEN);
        var done = save("Done", DUE_DATE, TaskStatus.DONE);

        // when / then
        mockMvc.perform(get("/tasks").param("status", "DONE").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(done.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingTasksByAreaShouldResultIntoTheTasksOfThisAreaOnly() throws Exception {
        // given
        save("Buy flowers", DUE_DATE, TaskStatus.OPEN, LifeArea.PERSONAL);
        var work = save("Prepare the review", DUE_DATE, TaskStatus.OPEN, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/tasks").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(work.id().toString())))
                .andExpect(jsonPath("$.items[0].area").value("WORK"))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingTasksByStatusAndAreaShouldResultIntoTheTasksMatchingBoth() throws Exception {
        // given
        save("Buy flowers", DUE_DATE, TaskStatus.DONE, LifeArea.PERSONAL);
        save("Prepare the review", DUE_DATE, TaskStatus.OPEN, LifeArea.WORK);
        var doneWork = save("Book the room", DUE_DATE, TaskStatus.DONE, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/tasks").param("status", "DONE").param("area", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(doneWork.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingTasksOfSeveralAreasShouldResultIntoTheTasksOfTheseAreas() throws Exception {
        // given
        save("Buy flowers", DUE_DATE, TaskStatus.OPEN, LifeArea.PERSONAL);
        save("Prepare the review", DUE_DATE, TaskStatus.OPEN, LifeArea.WORK);

        // when / then
        mockMvc.perform(get("/tasks").param("area", "PERSONAL", "WORK").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingTasksDueInARangeShouldResultIntoTheOpenAndDoneTasksDueInIt() throws Exception {
        // given
        var late = save("Late", DUE_DATE.plusHours(1), TaskStatus.DONE);
        var early = save("Early", DUE_DATE, TaskStatus.OPEN);
        save("Before", DUE_DATE.minusDays(1), TaskStatus.OPEN);
        save("After", DUE_DATE.plusDays(1), TaskStatus.OPEN);
        save("Without due date", null, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(get("/tasks/due")
                        .param("from", "2026-11-30T00:00:00+01:00")
                        .param("to", "2026-12-01T12:00:00+01:00")
                        .with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(early.id().toString(), late.id().toString())))
                .andExpect(jsonPath("$.items[1].status").value("DONE"))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingTasksDueInARangeByAreaAndProjectShouldResultIntoTheMatchingTasksOnly() throws Exception {
        // given
        var projectId = project(LifeArea.WORK, ProjectStatus.ACTIVE);
        var inProject = saveInProject(LifeArea.WORK, projectId, TaskStatus.OPEN);
        taskRepository.save(inProject.toBuilder().dueDate(DUE_DATE).build());
        save("Other work", DUE_DATE, TaskStatus.OPEN, LifeArea.WORK);
        save("Personal", DUE_DATE, TaskStatus.OPEN, LifeArea.PERSONAL);

        // when / then
        mockMvc.perform(get("/tasks/due")
                        .param("from", "2026-11-30T00:00:00+01:00")
                        .param("to", "2026-12-01T00:00:00+01:00")
                        .param("area", "WORK")
                        .with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(2));
        mockMvc.perform(get("/tasks/due")
                        .param("from", "2026-11-30T00:00:00+01:00")
                        .param("to", "2026-12-01T00:00:00+01:00")
                        .param("area", "WORK")
                        .param("project", projectId.toString())
                        .with(jwt()))
                .andExpect(jsonPath("$.items[*].id").value(contains(inProject.id().toString())))
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void thatListingTasksDueInARangeWithoutARangeShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/tasks/due").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingTasksDueInARangeWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // when / then
        mockMvc.perform(get("/tasks/due")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatListingTasksByTagShouldResultIntoTheTasksWithThisTagOnly() throws Exception {
        // given
        var tagged = save("Tagged", DUE_DATE, TaskStatus.OPEN);
        tag(tagged, "tax", "home");
        var other = save("Other", DUE_DATE, TaskStatus.OPEN);
        tag(other, "home");
        save("Untagged", DUE_DATE, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(get("/tasks").param("tag", " #Tax ").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(tagged.id().toString())))
                .andExpect(jsonPath("$.items[0].tags").value(contains("home", "tax")))
                .andExpect(jsonPath("$.totalCount").value(1));
        mockMvc.perform(get("/tasks").param("tag", "home").with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(2));
    }

    @Test
    void thatListingTasksByAnUnknownTagShouldResultIntoAnEmptyList() throws Exception {
        // given
        tag(save("Tagged", DUE_DATE, TaskStatus.OPEN), "tax");

        // when / then
        mockMvc.perform(get("/tasks").param("tag", "unknown").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.totalCount").value(0));
        mockMvc.perform(get("/tasks").param("tag", "###").with(jwt()))
                .andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void thatListingTasksWithoutTagsShouldResultIntoEmptyTagLists() throws Exception {
        // given
        save("Untagged", DUE_DATE, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(get("/tasks").with(jwt()))
                .andExpect(jsonPath("$.items[0].tags").isEmpty())
                .andExpect(content().string(not(containsString(":null"))));
    }

    @Test
    void thatListingTheTagsShouldResultIntoTheSortedTagsOfTheShownAreas() throws Exception {
        // given
        tag(save("Personal", DUE_DATE, TaskStatus.OPEN, LifeArea.PERSONAL), "home", "garden");
        tag(save("Work", DUE_DATE, TaskStatus.OPEN, LifeArea.WORK), "tax", "home");

        // when / then
        mockMvc.perform(get("/tasks/tags").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(contains("garden", "home", "tax")));
        mockMvc.perform(get("/tasks/tags").param("area", "WORK").with(jwt()))
                .andExpect(jsonPath("$").value(contains("home", "tax")));
    }

    @Test
    void thatUpdatingTheTagsOfATaskShouldResultIntoTheNormalizedTags() throws Exception {
        // given
        var task = save("Pay the electricity bill", DUE_DATE, TaskStatus.OPEN);
        tag(task, "old");

        // when / then
        mockMvc.perform(put("/tasks/{id}", task.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"title": "Pay the gas bill", "priority": "HIGH", "version": 0,
                         "tags": [" #Tax ", "TAX", "Home Office", ""]}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tags").value(contains("home office", "tax")))
                .andExpect(jsonPath("$.data.edited").value(true));
        assertThat(taskTagRepository.findByTaskId(task.id())).extracting(tag -> tag.tag())
                .containsExactlyInAnyOrder("tax", "home office");
    }

    @Test
    void thatUpdatingATaskWithoutTagsShouldResultIntoNoTags() throws Exception {
        // given
        var task = save("Pay the electricity bill", DUE_DATE, TaskStatus.OPEN);
        tag(task, "old");

        // when / then
        mockMvc.perform(put("/tasks/{id}", task.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"title": "Pay the gas bill", "priority": "HIGH", "version": 0}
                        """))
                .andExpect(jsonPath("$.data.tags").isEmpty());
        assertThat(taskTagRepository.findByTaskId(task.id())).isEmpty();
    }

    @Test
    void thatCompletingATaskShouldKeepItsTags() throws Exception {
        // given
        var task = save("Pay the electricity bill", DUE_DATE, TaskStatus.OPEN);
        tag(task, "tax");

        // when / then
        mockMvc.perform(post("/tasks/{id}/complete", task.id()).with(jwt()))
                .andExpect(jsonPath("$.data.tags").value(contains("tax")));
        mockMvc.perform(get("/tasks/{id}", task.id()).with(jwt()))
                .andExpect(jsonPath("$.data.tags").value(contains("tax")));
    }

    @Test
    void thatListingTasksWithAnUnknownAreaShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/tasks").param("area", "UNKNOWN").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingTasksWithAnUnknownStatusShouldResultIntoABadRequest() throws Exception {
        // when / then
        mockMvc.perform(get("/tasks").param("status", "UNKNOWN").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void thatListingTasksWithoutTokenShouldResultIntoUnauthorized() throws Exception {
        // when / then
        mockMvc.perform(get("/tasks")).andExpect(status().isUnauthorized());
    }

    @Test
    void thatGettingATaskShouldResultIntoItsDataAndAudit() throws Exception {
        // given
        var task = save("Pay the electricity bill", DUE_DATE, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(get("/tasks/{id}", task.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").doesNotExist())
                .andExpect(jsonPath("$.data.title").value("Pay the electricity bill"))
                .andExpect(jsonPath("$.data.description").value("Before the end of the month"))
                // Dates are returned in the time zone of the server, so the expected text depends on where the test runs.
                .andExpect(jsonPath("$.data.dueDate").value(DUE_DATE.atZoneSameInstant(ZoneId.systemDefault())
                        .toOffsetDateTime()
                        .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)))
                .andExpect(jsonPath("$.data.priority").value("NORMAL"))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.source").value("CORE"))
                .andExpect(jsonPath("$.data.sourceId").value(task.sourceId().toString()))
                .andExpect(jsonPath("$.data.area").value("PERSONAL"))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatGettingAnUnknownTaskShouldResultIntoNotFound() throws Exception {
        // when / then
        mockMvc.perform(get("/tasks/{id}", UUID.randomUUID()).with(jwt())).andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingATaskShouldResultIntoAnEditedTask() throws Exception {
        // given
        var task = save("Pay the electricity bill", DUE_DATE, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(put("/tasks/{id}", task.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"title": "Pay the gas bill", "priority": "HIGH", "version": 0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Pay the gas bill"))
                .andExpect(jsonPath("$.data.description").doesNotExist())
                .andExpect(jsonPath("$.data.dueDate").doesNotExist())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.priority").value("HIGH"))
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
        assertThat(taskRepository.findById(task.id())).get().extracting(Task::title).isEqualTo("Pay the gas bill");
    }

    @Test
    void thatUpdatingATaskWithAnotherAreaShouldResultIntoTheUnchangedArea() throws Exception {
        // given
        var task = save("Pay the electricity bill", DUE_DATE, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(put("/tasks/{id}", task.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"title": "Pay the gas bill", "priority": "HIGH", "area": "WORK", "version": 0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.area").value("PERSONAL"));
        assertThat(taskRepository.findById(task.id())).get().extracting(Task::area).isEqualTo(LifeArea.PERSONAL);
    }

    @Test
    void thatUpdatingATaskInAnOutdatedVersionShouldResultIntoAConflict() throws Exception {
        // given
        var task = save("Pay the electricity bill", DUE_DATE, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(put("/tasks/{id}", task.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"title": "Pay the gas bill", "priority": "HIGH", "version": 3}
                        """))
                .andExpect(status().isConflict());
        assertThat(taskRepository.findById(task.id())).get().extracting(Task::edited).isEqualTo(false);
    }

    @Test
    void thatUpdatingATaskWithoutTitleShouldResultIntoABadRequest() throws Exception {
        // given
        var task = save("Pay the electricity bill", DUE_DATE, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(put("/tasks/{id}", task.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"title": " ", "priority": "HIGH", "version": 0}
                        """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatCompletingAnOpenTaskShouldResultIntoADoneTaskWithCompletionDate() throws Exception {
        // given
        var task = save("Pay the electricity bill", DUE_DATE, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(post("/tasks/{id}/complete", task.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"))
                .andExpect(jsonPath("$.data.completedDate").isNotEmpty())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatCompletingADoneTaskShouldResultIntoAnUnchangedTask() throws Exception {
        // given
        var task = save("Pay the electricity bill", DUE_DATE, TaskStatus.DONE);

        // when / then
        mockMvc.perform(post("/tasks/{id}/complete", task.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatReopeningADoneTaskShouldResultIntoAnOpenTaskWithoutCompletionDate() throws Exception {
        // given
        var task = save("Pay the electricity bill", DUE_DATE, TaskStatus.DONE);

        // when / then
        mockMvc.perform(post("/tasks/{id}/reopen", task.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.completedDate").doesNotExist())
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.version").value(1));
    }

    @Test
    void thatReopeningAnOpenTaskShouldResultIntoAnUnchangedTask() throws Exception {
        // given
        var task = save("Pay the electricity bill", DUE_DATE, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(post("/tasks/{id}/reopen", task.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    private void tag(Task task, String... tags) {
        for (var tag : tags) {
            aggregateTemplate.insert(new TaskTag(null, task.id(), tag));
        }
    }

    private Task save(String title, OffsetDateTime dueDate, TaskStatus status) {
        return save(title, dueDate, status, LifeArea.PERSONAL);
    }

    private Task save(String title, OffsetDateTime dueDate, TaskStatus status, LifeArea area) {
        return taskRepository.save(Task.builder()
                .source(TaskSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(area)
                .title(title)
                .description("Before the end of the month")
                .dueDate(dueDate)
                .priority(TaskPriority.NORMAL)
                .status(status)
                .completedDate(status == TaskStatus.DONE ? DUE_DATE : null)
                .edited(false)
                .build());
    }

    @Test
    void thatListingTasksByProjectShouldResultIntoTasksOfThisProjectOnly() throws Exception {
        // given
        var projectId = UUID.randomUUID();
        var first = saveInProject(LifeArea.PERSONAL, projectId, TaskStatus.OPEN);
        var second = saveInProject(LifeArea.PERSONAL, projectId, TaskStatus.DONE);
        saveInProject(LifeArea.PERSONAL, UUID.randomUUID(), TaskStatus.OPEN);
        saveInProject(LifeArea.PERSONAL, null, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(get("/tasks").param("project", projectId.toString()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id")
                        .value(containsInAnyOrder(first.id().toString(), second.id().toString())))
                .andExpect(jsonPath("$.items[0].projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.totalCount").value(2));
        mockMvc.perform(get("/tasks").param("project", projectId.toString()).param("status", "OPEN").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains(first.id().toString())));
    }

    @Test
    void thatUpdatingaTaskWithAnActiveProjectOfTheAreaShouldResultIntoThatProject() throws Exception {
        // given
        var task = saveInProject(LifeArea.PERSONAL, null, TaskStatus.OPEN);
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ACTIVE);

        // when / then
        mockMvc.perform(update(task, projectId, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.data.edited").value(true));
        assertThat(taskRepository.findById(task.id())).get().extracting(Task::projectId).isEqualTo(projectId);
    }

    @Test
    void thatUpdatingaTaskWithAnUnknownOrForeignOrInactiveProjectShouldResultIntoABadRequest() throws Exception {
        // given
        var task = saveInProject(LifeArea.PERSONAL, null, TaskStatus.OPEN);
        var projects = List.of(
                UUID.randomUUID(),
                project(LifeArea.WORK, ProjectStatus.ACTIVE),
                project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED),
                project(LifeArea.PERSONAL, ProjectStatus.PROPOSED));

        // when / then
        for (var projectId : projects) {
            mockMvc.perform(update(task, projectId, 0)).andExpect(status().isBadRequest());
        }
        assertThat(taskRepository.findById(task.id())).get().extracting(Task::projectId).isNull();
    }

    @Test
    void thatUpdatingaTaskKeepsItsProjectEvenIfArchivedAndWithoutProjectIdRemovesIt() throws Exception {
        // given
        var projectId = project(LifeArea.PERSONAL, ProjectStatus.ARCHIVED);
        var task = saveInProject(LifeArea.PERSONAL, projectId, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(update(task, projectId, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()));
        mockMvc.perform(update(task, null, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectId").doesNotExist());
    }

    private MockHttpServletRequestBuilder update(Task task, UUID projectId, long version) {
        var project = projectId == null ? "" : ", \"projectId\": \"" + projectId + "\"";
        return put("/tasks/{id}", task.id()).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\": \"Pay the gas bill\", \"priority\": \"HIGH\", \"version\": " + version + project + "}");
    }

    private UUID project(LifeArea area, ProjectStatus status) {
        var projectId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 0, area, status));
        return projectId;
    }

    private Task saveInProject(LifeArea area, UUID projectId, TaskStatus status) {
        return taskRepository.save(Task.builder()
                .source(TaskSource.CORE)
                .sourceId(UUID.randomUUID())
                .area(area)
                .projectId(projectId)
                .status(status)
                .title("Pay the gas bill")
                .description("Before the end of the month")
                .priority(TaskPriority.NORMAL)
                .completedDate(null)
                .edited(false)
                .build());
    }

    @Test
    void thatGettingTaskWithOriginShouldResultIntoItsOrigin() throws Exception {
        // given
        var saved = saveInProject(LifeArea.PERSONAL, null, TaskStatus.OPEN);
        var withOrigin = taskRepository.save(saved.toBuilder()
                .originSource(OriginSource.MAIL)
                .originFrom("Power company <billing@power.test>")
                .originSubject("Invoice 4711")
                .build());
        var withoutOrigin = saveInProject(LifeArea.PERSONAL, null, TaskStatus.OPEN);

        // when / then
        mockMvc.perform(get("/tasks/{id}", withOrigin.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin.source").value("MAIL"))
                .andExpect(jsonPath("$.data.origin.from").value("Power company <billing@power.test>"))
                .andExpect(jsonPath("$.data.origin.subject").value("Invoice 4711"));
        mockMvc.perform(get("/tasks/{id}", withoutOrigin.id()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.origin").doesNotExist());
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        // Behind Traefik the service is called via http, while the browser sends its https origin.
        var request = post("/tasks/{id}/complete", UUID.randomUUID())
                .with(jwt())
                .header(HttpHeaders.ORIGIN, "https://andy.internal")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "andy.internal");

        // when
        var result = mockMvc.perform(request);

        // then
        result.andExpect(status().isNotFound());
    }
}
