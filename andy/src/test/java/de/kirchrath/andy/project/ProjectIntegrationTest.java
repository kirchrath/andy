package de.kirchrath.andy.project;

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
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.project.api.ProjectStatusDto;
import de.kirchrath.andy.project.data.entity.Project;
import de.kirchrath.andy.project.data.entity.ProjectStatus;
import de.kirchrath.andy.project.data.repository.ProjectRepository;
import de.kirchrath.andy.project.dto.ProjectChangedDto;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ProjectIntegrationTest {

    private static final String TOPIC = "andy_project_project";
    private static final String PATH = "/t/{tenantId}/projects";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private ProjectRepository projectRepository;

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
    void thatCreatingAProjectShouldResultIntoAnActiveProjectAnEventAndASignal() throws Exception {
        // when
        var location = mockMvc.perform(member(post(PATH, tenantId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "  Moving  ", "description": " New flat "}"""))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var id = UUID.fromString(location.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1"));

        // then
        var stored = context.callInTenant(tenantId, () -> projectRepository.findById(id)).orElseThrow();
        assertThat(stored).extracting(Project::name, Project::nameKey, Project::description, Project::status)
                .containsExactly("Moving", "moving", "New flat", ProjectStatus.ACTIVE);
        var event = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publish(eq(TOPIC), eq(id), event.capture());
        assertThat(event.getValue()).isInstanceOfSatisfying(ProjectEventDto.class, published -> {
            assertThat(published.id()).isEqualTo(id);
            assertThat(published.data().name()).isEqualTo("Moving");
            assertThat(published.data().status()).isEqualTo(ProjectStatusDto.ACTIVE);
            assertThat(published.audit().createdBy()).isEqualTo(userId.toString());
        });
        verify(push).toTenant("projects", new ProjectChangedDto(id));
    }

    @Test
    void thatAnInvalidOrDuplicateProjectShouldResultIntoBadRequestOrConflict() throws Exception {
        // given
        save(project("Moving", ProjectStatus.ACTIVE));
        save(project("Old idea", ProjectStatus.REJECTED));

        // when / then
        for (var body : List.of("""
                {"name": " "}""", """
                {"description": "No name"}""")) {
            mockMvc.perform(member(post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(member(post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": " MOVING "}"""))
                .andExpect(status().isConflict());
        mockMvc.perform(member(post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Old idea"}"""))
                .andExpect(status().isCreated());
        verify(eventPublisher, times(1)).publish(eq(TOPIC), any(), any());
    }

    @Test
    void thatListingProjectsShouldResultIntoTheNewestFirstWithoutNullsAndFilterByStatusAndPage() throws Exception {
        // given
        var first = save(project("First", ProjectStatus.ACTIVE));
        var second = save(project("Second", ProjectStatus.ARCHIVED));
        var third = save(project("Third", ProjectStatus.ACTIVE));

        // when / then
        mockMvc.perform(member(get(PATH, tenantId)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.totalCount").value(3))
                .andExpect(jsonPath("$.items[0].id").value(third.id().toString()))
                .andExpect(jsonPath("$.items[1].id").value(second.id().toString()))
                .andExpect(jsonPath("$.items[2].id").value(first.id().toString()))
                .andExpect(jsonPath("$.items[0].description").doesNotExist());
        mockMvc.perform(member(get(PATH, tenantId)).param("status", "ACTIVE"))
                .andExpect(jsonPath("$.totalCount").value(2));
        mockMvc.perform(member(get(PATH, tenantId)).param("size", "2"))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items.length()").value(2));
    }

    @Test
    void thatGettingAProjectShouldResultIntoItsDataAndAuditAndAnUnknownOneIntoNotFound() throws Exception {
        // given
        var project = save(project("Moving", ProjectStatus.PROPOSED));

        // when / then
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, project.id())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.data.name").value("Moving"))
                .andExpect(jsonPath("$.data.status").value("PROPOSED"))
                .andExpect(jsonPath("$.audit.version").value(0));
        mockMvc.perform(member(get(PATH + "/{id}", tenantId, UUID.randomUUID()))).andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingAProjectShouldResultIntoItsNewNameAnEventAndASignal() throws Exception {
        // given
        var project = save(project("Old", ProjectStatus.PROPOSED));

        // when
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, project.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "New", "description": "Text", "version": 0}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("New"))
                .andExpect(jsonPath("$.data.description").value("Text"))
                .andExpect(jsonPath("$.data.status").value("PROPOSED"))
                .andExpect(jsonPath("$.audit.lastModifiedBy").value(userId.toString()))
                .andExpect(jsonPath("$.audit.version").value(1));

        // then
        verify(eventPublisher).publish(eq(TOPIC), eq(project.id()), any(ProjectEventDto.class));
        verify(push).toTenant("projects", new ProjectChangedDto(project.id()));
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, project.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "New", "version": 1}"""))
                .andExpect(jsonPath("$.data.description").doesNotExist());
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, project.id()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "New", "description": "  ", "version": 2}"""))
                .andExpect(jsonPath("$.data.description").doesNotExist());
    }

    @Test
    void thatAnOutdatedOrInvalidOrConflictingUpdateShouldResultIntoConflictOrBadRequestAndNoEvent() throws Exception {
        // given
        var project = save(project("Old", ProjectStatus.ACTIVE));
        save(project("Taken", ProjectStatus.ACTIVE));
        var archived = save(project("Done", ProjectStatus.ARCHIVED));
        var rejected = save(project("Dropped", ProjectStatus.REJECTED));

        // when / then
        var body = """
                {"name": "%s", "version": %d}""";
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, project.id())).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("New", 7))).andExpect(status().isConflict());
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, project.id())).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("taken", 0))).andExpect(status().isConflict());
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, archived.id())).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("New", 0))).andExpect(status().isConflict());
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, rejected.id())).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("New", 0))).andExpect(status().isConflict());
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, project.id())).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted(" ", 0))).andExpect(status().isBadRequest());
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, project.id())).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "New"}""")).andExpect(status().isBadRequest());
        mockMvc.perform(member(put(PATH + "/{id}", tenantId, UUID.randomUUID())).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("New", 0))).andExpect(status().isNotFound());
        verify(eventPublisher, never()).publish(any(), any(), any());
    }

    @Test
    void thatTheStatusTransitionsShouldResultIntoTheStatusOnceNoChangeWhenRepeatedAndConflictOtherwise()
            throws Exception {
        // given
        var proposed = save(project("Idea", ProjectStatus.PROPOSED));
        var other = save(project("Other idea", ProjectStatus.PROPOSED));
        var active = save(project("Running", ProjectStatus.ACTIVE));

        // when / then
        transition(proposed, "confirm", "ACTIVE", 1);
        transition(proposed, "confirm", "ACTIVE", 1);
        transition(proposed, "archive", "ARCHIVED", 2);
        transition(proposed, "archive", "ARCHIVED", 2);
        transition(proposed, "reactivate", "ACTIVE", 3);
        transition(other, "reject", "REJECTED", 1);
        transition(other, "reject", "REJECTED", 1);
        for (var invalid : List.of("confirm", "archive", "reactivate")) {
            mockMvc.perform(member(post(PATH + "/{id}/" + invalid, tenantId, other.id())))
                    .andExpect(status().isConflict());
        }
        mockMvc.perform(member(post(PATH + "/{id}/reject", tenantId, active.id()))).andExpect(status().isConflict());
        mockMvc.perform(member(post(PATH + "/{id}/reactivate", tenantId, active.id())))
                .andExpect(jsonPath("$.audit.version").value(0));
        mockMvc.perform(member(post(PATH + "/{id}/confirm", tenantId, UUID.randomUUID())))
                .andExpect(status().isNotFound());
        verify(push, times(4)).toTenant(eq("projects"), any(ProjectChangedDto.class));
    }

    @Test
    void thatTheProjectsOfAnotherTenantShouldResultIntoNotFound() throws Exception {
        // given
        var project = save(project("Secret", ProjectStatus.ACTIVE));
        var otherTenant = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(otherTenant, "Club"));
        var memberOfOther = jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", otherTenant.toString(), "role", "OWNER"))));

        // when / then
        mockMvc.perform(get(PATH + "/{id}", tenantId, project.id()).with(memberOfOther))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(PATH + "/{id}", otherTenant, project.id()).with(memberOfOther))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(PATH, otherTenant).with(memberOfOther)).andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection() throws Exception {
        // given
        var project = save(project("Moving", ProjectStatus.ACTIVE));

        // when / then
        mockMvc.perform(member(post(PATH + "/{id}/archive", tenantId, project.id()))
                        .header(HttpHeaders.ORIGIN, "https://andy.internal")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "andy.internal")
                        .header("X-Forwarded-Port", "443"))
                .andExpect(status().isOk());
    }

    private void transition(Project project, String action, String expectedStatus, int expectedVersion)
            throws Exception {
        mockMvc.perform(member(post(PATH + "/{id}/" + action, tenantId, project.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(expectedStatus))
                .andExpect(jsonPath("$.audit.version").value(expectedVersion));
    }

    private Project project(String name, ProjectStatus status) {
        return Project.builder().name(name).nameKey(name.toLowerCase()).status(status).build();
    }

    private Project save(Project project) {
        return context.callInTenant(tenantId, () -> projectRepository.save(project));
    }

    private MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }
}
