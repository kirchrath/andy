package de.kirchrath.andy.analysis;

import de.kirchrath.andy.analysis.data.entity.InputElement;
import de.kirchrath.andy.analysis.data.entity.ElementType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.analysis.dto.InputChangedDto;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class InputIntegrationTest {

    private static final String PATH = "/t/{tenantId}/inputs";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private de.kirchrath.andy.project.data.repository.ProjectRepository projectRepository;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private Push push;

    private UUID tenantId;
    private UUID userId;

    @Autowired
    private de.kirchrath.andy.analysis.data.repository.InputRepository inputRepository;

    @Autowired
    private de.kirchrath.andy.analysis.data.repository.InputElementRepository elementRepository;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        clearInvocations(push);
    }

    @Test
    void thatAMemberGivingAnInputShouldResultIntoAcceptedAndASignalAfterTheCommit() throws Exception {
        // given / when
        var response = mockMvc.perform(create("  Buy milk tomorrow  "))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").exists())
                .andReturn().getResponse().getContentAsString();

        // then
        var id = UUID.fromString(response.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1"));
        verify(push).toTenant("inputs", new InputChangedDto(id));
        mockMvc.perform(as(get(PATH, tenantId)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].text").value("Buy milk tomorrow"))
                .andExpect(jsonPath("$.items[0].status").value("RECEIVED"))
                .andExpect(jsonPath("$.items[0].createdBy").value(userId.toString()));
        assertThat(context.callInTenant(tenantId, () -> inputRepository.findById(id)).orElseThrow().triggeredBy())
                .isEqualTo(userId.toString());
    }

    @Test
    void thatAnInputWithAnActiveProjectShouldKeepItAndAnUnavailableOneShouldResultIntoBadRequest() throws Exception {
        // given
        var active = project(de.kirchrath.andy.project.data.entity.ProjectStatus.ACTIVE, "Moving");
        var proposed = project(de.kirchrath.andy.project.data.entity.ProjectStatus.PROPOSED, "Idea");

        // when / then
        mockMvc.perform(as(post(PATH, tenantId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \"Pack boxes\", \"projectId\": \"" + active + "\"}")))
                .andExpect(status().isAccepted());
        for (var unavailable : List.of(proposed, UUID.randomUUID())) {
            mockMvc.perform(as(post(PATH, tenantId).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\": \"Pack boxes\", \"projectId\": \"" + unavailable + "\"}")))
                    .andExpect(status().isBadRequest());
        }
        var stored = context.callInTenant(tenantId, () -> jdbcClient.sql("SELECT project_id FROM input")
                .query(UUID.class).list());
        assertThat(stored).containsExactly(active);
    }

    private UUID project(de.kirchrath.andy.project.data.entity.ProjectStatus status, String name) {
        return context.callInTenant(tenantId, () -> projectRepository.save(
                de.kirchrath.andy.project.data.entity.Project.builder()
                        .name(name).nameKey(name.toLowerCase()).status(status).build()).id());
    }

    @Test
    void thatInvalidInputsShouldResultIntoBadRequest() throws Exception {
        // given / when / then
        mockMvc.perform(create(" ")).andExpect(status().isBadRequest());
        mockMvc.perform(create("x".repeat(10_001))).andExpect(status().isBadRequest());
        mockMvc.perform(as(post(PATH, tenantId).contentType(MediaType.APPLICATION_JSON).content("{}")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(push);
    }

    @Test
    void thatTheListShouldResultIntoTheNewestFirstInPages() throws Exception {
        // given
        for (var text : List.of("first", "second", "third")) {
            mockMvc.perform(create(text)).andExpect(status().isAccepted());
        }

        // when / then
        mockMvc.perform(as(get(PATH, tenantId).param("size", "2")))
                .andExpect(jsonPath("$.totalCount").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].text").value("third"))
                .andExpect(jsonPath("$.items[1].text").value("second"));
        mockMvc.perform(as(get(PATH, tenantId).param("size", "2").param("page", "1")))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].text").value("first"));
    }

    @Test
    void thatTheListShouldShowTheElementsTheAnalysisFoundInTheOrderOfTheFinding() throws Exception {
        // given
        mockMvc.perform(create("with elements")).andExpect(status().isAccepted());
        mockMvc.perform(create("without elements")).andExpect(status().isAccepted());
        var inputId = context.callInTenant(tenantId, () -> inputRepository.findAll()).stream()
                .filter(input -> input.text().equals("with elements")).findFirst().orElseThrow().id();
        var taskId = UUID.randomUUID();
        var noteId = UUID.randomUUID();
        context.runInTenant(tenantId, () -> elementRepository.saveAll(List.of(
                InputElement.builder().id(noteId).inputId(inputId).type(ElementType.NOTE).title("Trip").position(1).build(),
                InputElement.builder().id(taskId).inputId(inputId).type(ElementType.TASK).title("Pack").position(0).build())));

        // when / then
        mockMvc.perform(as(get(PATH, tenantId)))
                .andExpect(jsonPath("$.items[?(@.text == 'with elements')].elements[0].type").value("TASK"))
                .andExpect(jsonPath("$.items[?(@.text == 'with elements')].elements[0].id").value(taskId.toString()))
                .andExpect(jsonPath("$.items[?(@.text == 'with elements')].elements[0].title").value("Pack"))
                .andExpect(jsonPath("$.items[?(@.text == 'with elements')].elements[1].type").value("NOTE"))
                .andExpect(jsonPath("$.items[?(@.text == 'without elements')].elements.length()").value(0));
    }

    @Test
    void thatAFailedInputShouldResultIntoReceivedAgainAfterRetry() throws Exception {
        // given
        var id = insert("FAILED", 3);
        clearInvocations(push);

        // when
        mockMvc.perform(as(post(PATH + "/{id}/retry", tenantId, id))).andExpect(status().isAccepted());

        // then
        verify(push).toTenant("inputs", new InputChangedDto(id));
        mockMvc.perform(as(get(PATH, tenantId))).andExpect(jsonPath("$.items[0].status").value("RECEIVED"));
        var attempts = context.callInTenant(tenantId, () -> jdbcClient.sql("SELECT attempts FROM input")
                .query(Integer.class).single());
        org.assertj.core.api.Assertions.assertThat(attempts).isZero();
    }

    @Test
    void thatRetryingAnInputThatHasNotFailedShouldResultIntoConflict() throws Exception {
        // given
        var id = insert("QUEUED", 0);

        // when / then
        mockMvc.perform(as(post(PATH + "/{id}/retry", tenantId, id))).andExpect(status().isConflict());
    }

    @Test
    void thatRetryingAnUnknownInputShouldResultIntoNotFound() throws Exception {
        // given / when / then
        mockMvc.perform(as(post(PATH + "/{id}/retry", tenantId, UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void thatAUserOfAnotherTenantShouldResultIntoNotFound() throws Exception {
        // given
        var other = jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", UUID.randomUUID().toString(), "role", "MEMBER"))));

        // when / then
        mockMvc.perform(get(PATH, tenantId).with(other)).andExpect(status().isNotFound());
    }

    private UUID insert(String status, int attempts) {
        var id = UUID.randomUUID();
        context.callInTenant(tenantId, () -> jdbcClient.sql("""
                INSERT INTO input (id, text, status, attempts, created_date, last_modified_date, created_by,
                    last_modified_by, version)
                VALUES (?, 'text', ?, ?, now(), now(), 'system', 'system', 0)""")
                .param(id).param(status).param(attempts).update());
        return id;
    }

    private MockHttpServletRequestBuilder create(String text) {
        return as(post(PATH, tenantId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\": \"" + text + "\"}"));
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }
}
