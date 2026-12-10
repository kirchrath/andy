package de.kirchrath.andy.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.task.api.TaskPriorityDto;
import de.kirchrath.andy.task.api.TaskSourceDto;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskPriority;
import de.kirchrath.andy.task.data.entity.TaskSource;
import de.kirchrath.andy.task.data.entity.TaskStatus;
import de.kirchrath.andy.task.data.repository.TaskRepository;
import de.kirchrath.andy.task.dto.TaskChangedDto;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class TaskIntegrationTest {

    private static final String TOPIC = "andy_task_task";
    private static final OffsetDateTime DAY = OffsetDateTime.of(2026, 12, 7, 0, 0, 0, 0, ZoneOffset.UTC);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private de.kirchrath.andy.task.services.TaskTags taskTags;

    @Autowired
    private org.springframework.transaction.support.TransactionTemplate transactionTemplate;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private Push push;

    private UUID tenantId;
    private UUID userId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        clearInvocations(eventPublisher, push);
    }

    @Test
    void thatListingTasksShouldResultIntoDueTasksFirstAndTasksWithoutDueDateLastWithoutNulls() throws Exception {
        // given
        var withoutDueDate = save(task("Without due date").build());
        var later = save(task("Later").dueDate(DAY.plusDays(2)).build());
        var earlier = save(task("Earlier").dueDate(DAY.plusDays(1)).build());

        // when / then
        mockMvc.perform(member(get("/t/{tenantId}/tasks", tenantId)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.totalCount").value(3))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.items[0].id").value(earlier.id().toString()))
                .andExpect(jsonPath("$.items[0].priority").value("CRITICAL"))
                .andExpect(jsonPath("$.items[0].status").value("OPEN"))
                .andExpect(jsonPath("$.items[0].edited").value(false))
                .andExpect(jsonPath("$.items[1].id").value(later.id().toString()))
                .andExpect(jsonPath("$.items[2].id").value(withoutDueDate.id().toString()))
                .andExpect(jsonPath("$.items[2].dueDate").doesNotExist());
    }

    @Test
    void thatListingTasksByStatusAndPageShouldResultIntoOnlyThoseTasks() throws Exception {
        // given
        save(task("Open 1").dueDate(DAY).build());
        save(task("Open 2").dueDate(DAY.plusDays(1)).build());
        var done = save(task("Done").status(TaskStatus.DONE).completedDate(DAY).build());

        // when / then
        mockMvc.perform(member(get("/t/{tenantId}/tasks", tenantId)).param("status", "DONE"))
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].id").value(done.id().toString()));
        mockMvc.perform(member(get("/t/{tenantId}/tasks", tenantId)).param("status", "OPEN")
                        .param("page", "1").param("size", "1"))
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items[0].title").value("Open 2"));
        mockMvc.perform(member(get("/t/{tenantId}/tasks", tenantId)).param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatListingTasksDueInARangeShouldResultIntoTheTasksFromIncludedToExcludedInOnePage() throws Exception {
        // given
        save(task("Before").dueDate(DAY.minusSeconds(1)).build());
        var first = save(task("First").dueDate(DAY).build());
        var done = save(task("Done").dueDate(DAY.plusHours(1)).status(TaskStatus.DONE).completedDate(DAY).build());
        save(task("After").dueDate(DAY.plusDays(1)).build());
        save(task("Without due date").build());

        // when / then
        mockMvc.perform(member(get("/t/{tenantId}/tasks/due", tenantId))
                        .param("from", DAY.toString()).param("to", DAY.plusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.items[0].id").value(first.id().toString()))
                .andExpect(jsonPath("$.items[1].id").value(done.id().toString()));
    }

    @Test
    void thatGettingATaskShouldResultIntoItsDataWithSourceOriginAndAudit() throws Exception {
        // given
        var sourceId = UUID.randomUUID();
        var task = save(task("Call back").description("About the offer").dueDate(DAY).sourceId(sourceId)
                .originFrom("anna@example.org").originSubject("Offer").build());

        // when / then
        mockMvc.perform(member(get("/t/{tenantId}/tasks/{id}", tenantId, task.id())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.title").value("Call back"))
                .andExpect(jsonPath("$.data.description").value("About the offer"))
                .andExpect(jsonPath("$.data.priority").value("CRITICAL"))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.source").value("MANUAL"))
                .andExpect(jsonPath("$.data.sourceId").value(sourceId.toString()))
                .andExpect(jsonPath("$.data.origin.from").value("anna@example.org"))
                .andExpect(jsonPath("$.data.origin.subject").value("Offer"))
                .andExpect(jsonPath("$.data.edited").value(false))
                .andExpect(jsonPath("$.audit.createdBy").value("system"))
                .andExpect(jsonPath("$.audit.version").value(0));
    }

    @Test
    void thatGettingATaskWithoutOriginShouldResultIntoNoOrigin() throws Exception {
        // given
        var task = save(task("Plain").build());

        // when / then
        mockMvc.perform(member(get("/t/{tenantId}/tasks/{id}", tenantId, task.id())))
                .andExpect(jsonPath("$.data.origin").doesNotExist());
    }

    @Test
    void thatAnUnknownTaskShouldResultIntoNotFound() throws Exception {
        // given
        var unknown = UUID.randomUUID();

        // when / then
        mockMvc.perform(member(get("/t/{tenantId}/tasks/{id}", tenantId, unknown))).andExpect(status().isNotFound());
        mockMvc.perform(member(post("/t/{tenantId}/tasks/{id}/complete", tenantId, unknown)))
                .andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingATaskShouldResultIntoAnEditedTaskChangedByTheMemberAnEventAndASignal() throws Exception {
        // given
        var task = save(task("Old").dueDate(DAY).build());

        // when
        mockMvc.perform(member(put("/t/{tenantId}/tasks/{id}", tenantId, task.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "New", "description": "Details", "priority": "LOW", "version": 0}"""))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.title").value("New"))
                .andExpect(jsonPath("$.data.description").value("Details"))
                .andExpect(jsonPath("$.data.dueDate").doesNotExist())
                .andExpect(jsonPath("$.data.priority").value("LOW"))
                .andExpect(jsonPath("$.data.edited").value(true))
                .andExpect(jsonPath("$.audit.lastModifiedBy").value(userId.toString()))
                .andExpect(jsonPath("$.audit.version").value(1));

        // then
        var event = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publish(eq(TOPIC), eq(task.id()), event.capture());
        assertThat(event.getValue()).isInstanceOfSatisfying(TaskEventDto.class, published -> {
            assertThat(published.id()).isEqualTo(task.id());
            assertThat(published.data().title()).isEqualTo("New");
            assertThat(published.data().priority()).isEqualTo(TaskPriorityDto.LOW);
            assertThat(published.data().source()).isEqualTo(TaskSourceDto.MANUAL);
            assertThat(published.data().origin()).isNull();
            assertThat(published.audit().lastModifiedBy()).isEqualTo(userId.toString());
        });
        verify(push).toTenant("tasks", new TaskChangedDto(task.id()));
    }

    @Test
    void thatUpdatingAnOutdatedVersionShouldResultIntoConflictAndNoEvent() throws Exception {
        // given
        var task = save(task("Old").build());

        // when / then
        mockMvc.perform(member(put("/t/{tenantId}/tasks/{id}", tenantId, task.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "New", "priority": "LOW", "version": 7}"""))
                .andExpect(status().isConflict());
        verify(eventPublisher, never()).publish(any(), any(), any());
        verify(push, never()).toTenant(any(), any());
    }

    @Test
    void thatAnInvalidUpdateShouldResultIntoBadRequest() throws Exception {
        // given
        var task = save(task("Old").build());

        // when / then
        mockMvc.perform(member(put("/t/{tenantId}/tasks/{id}", tenantId, task.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": " ", "priority": "LOW", "version": 0}"""))
                .andExpect(status().isBadRequest());
        mockMvc.perform(member(put("/t/{tenantId}/tasks/{id}", tenantId, task.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "New", "version": 0}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatCompletingAndReopeningATaskShouldResultIntoTheStatusOnceAndNoChangeWhenRepeated() throws Exception {
        // given
        var task = save(task("Do it").build());

        // when / then
        mockMvc.perform(member(post("/t/{tenantId}/tasks/{id}/complete", tenantId, task.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"))
                .andExpect(jsonPath("$.data.completedDate").exists())
                .andExpect(jsonPath("$.data.edited").value(true));
        mockMvc.perform(member(post("/t/{tenantId}/tasks/{id}/complete", tenantId, task.id())))
                .andExpect(jsonPath("$.audit.version").value(1));
        mockMvc.perform(member(post("/t/{tenantId}/tasks/{id}/reopen", tenantId, task.id())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andExpect(jsonPath("$.data.completedDate").doesNotExist());
        mockMvc.perform(member(post("/t/{tenantId}/tasks/{id}/reopen", tenantId, task.id())))
                .andExpect(jsonPath("$.audit.version").value(2));
        verify(push, times(2)).toTenant("tasks", new TaskChangedDto(task.id()));
        assertThat(context.callInTenant(tenantId, () -> taskRepository.findById(task.id())))
                .get().extracting(Task::status).isEqualTo(TaskStatus.OPEN);
    }

    @Test
    void thatTheTasksOfAnotherTenantShouldResultIntoNotFound() throws Exception {
        // given
        var task = save(task("Secret").build());
        var otherTenant = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(otherTenant, "Club"));
        var memberOfOther = jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", otherTenant.toString(), "role", "OWNER"))));

        // when / then
        mockMvc.perform(get("/t/{tenantId}/tasks/{id}", tenantId, task.id()).with(memberOfOther))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/t/{tenantId}/tasks/{id}", otherTenant, task.id()).with(memberOfOther))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/t/{tenantId}/tasks", otherTenant).with(memberOfOther))
                .andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        var task = save(task("Old").build());

        // when / then
        mockMvc.perform(member(post("/t/{tenantId}/tasks/{id}/complete", tenantId, task.id()))
                        .header(HttpHeaders.ORIGIN, "https://andy.internal")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "andy.internal")
                        .header("X-Forwarded-Port", "443"))
                .andExpect(status().isOk());
    }

    @Test
    void thatTagsOfAnUpdateShouldBeNormalizedStoredReturnedAndPublished() throws Exception {
        // given
        var task = save(task("Fix NAS").build());

        // when
        mockMvc.perform(member(put("/t/{tenantId}/tasks/{id}", tenantId, task.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Fix NAS", "priority": "HIGH", "tags": [" Work ", "#nas", "work", " "],
                                 "version": 0}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tags[0]").value("nas"))
                .andExpect(jsonPath("$.data.tags[1]").value("work"))
                .andExpect(jsonPath("$.data.tags.length()").value(2));

        // then
        var event = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publish(eq(TOPIC), eq(task.id()), event.capture());
        assertThat(((TaskEventDto) event.getValue()).data().tags()).containsExactly("nas", "work");
        mockMvc.perform(member(get("/t/{tenantId}/tasks/{id}", tenantId, task.id())))
                .andExpect(jsonPath("$.data.tags.length()").value(2));
        mockMvc.perform(member(put("/t/{tenantId}/tasks/{id}", tenantId, task.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Fix NAS", "priority": "HIGH", "version": 1}"""))
                .andExpect(jsonPath("$.data.tags.length()").value(0));
    }

    @Test
    void thatListingByTagShouldResultIntoOnlyTheTasksWithTheTagAndTheTagsOfAllTasksShouldBeListed() throws Exception {
        // given
        var nas = save(task("NAS").build());
        var doneNas = save(task("Done NAS").status(TaskStatus.DONE).completedDate(DAY).build());
        var other = save(task("Other").build());
        context.runInTenant(tenantId, () -> {
            tagsOf(nas, "nas", "work");
            tagsOf(doneNas, "nas");
            tagsOf(other, "home");
        });

        // when / then
        mockMvc.perform(member(get("/t/{tenantId}/tasks", tenantId)).param("tag", " #NAS "))
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].tags").isArray());
        mockMvc.perform(member(get("/t/{tenantId}/tasks", tenantId)).param("tag", "nas").param("status", "DONE"))
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].id").value(doneNas.id().toString()));
        mockMvc.perform(member(get("/t/{tenantId}/tasks", tenantId)).param("tag", "unknown"))
                .andExpect(jsonPath("$.totalCount").value(0))
                .andExpect(jsonPath("$.items.length()").value(0));
        mockMvc.perform(member(get("/t/{tenantId}/tasks", tenantId)).param("tag", " "))
                .andExpect(jsonPath("$.totalCount").value(0));
        mockMvc.perform(member(get("/t/{tenantId}/tasks/tags", tenantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("home"))
                .andExpect(jsonPath("$[1]").value("nas"))
                .andExpect(jsonPath("$[2]").value("work"))
                .andExpect(jsonPath("$.length()").value(3));
        mockMvc.perform(member(get("/t/{tenantId}/tasks/due", tenantId)
                        .param("from", DAY.toString()).param("to", DAY.plusDays(1).toString())))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    private void tagsOf(Task task, String... tags) {
        transactionTemplate.executeWithoutResult(status -> taskTags.replace(task, List.of(tags)));
    }

    private Task.TaskBuilder task(String title) {
        return Task.builder()
                .source(TaskSource.MANUAL)
                .title(title)
                .priority(TaskPriority.CRITICAL)
                .status(TaskStatus.OPEN)
                .edited(false);
    }

    private Task save(Task task) {
        return context.callInTenant(tenantId, () -> taskRepository.save(task));
    }

    private MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }
}
