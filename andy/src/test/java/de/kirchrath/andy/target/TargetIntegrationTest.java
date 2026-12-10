package de.kirchrath.andy.target;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.target.data.entity.Target;
import de.kirchrath.andy.target.data.repository.TargetRepository;
import de.kirchrath.andy.target.exception.TargetFailureException;
import de.kirchrath.andy.target.outbound.CaldavTargetClient;
import de.kirchrath.andy.target.outbound.GitTargetClient;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class TargetIntegrationTest {

    private static final String PATH = "/t/{tenantId}/targets";
    private static final String CREATE = """
            {"kind": "APPOINTMENT", "name": " Work ", "url": " https://93.184.216.34/dav/work/ ", "username": " me ",
             "password": "secret"}""";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TargetRepository repository;

    @Autowired
    private TenantEncryption encryption;

    @MockitoBean
    private CaldavTargetClient client;

    @MockitoBean
    private GitTargetClient gitClient;

    private UUID tenantId;
    private String user;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        user = UUID.randomUUID().toString();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatCreatingATargetShouldResultIntoAnEncryptedPasswordAndTheMemberAsOwner() throws Exception {
        // when
        var id = create(user, CREATE);

        // then
        var stored = context.callInTenant(tenantId, () -> repository.findById(id)).orElseThrow();
        assertThat(stored).extracting(Target::owner, Target::name, Target::url, Target::username, Target::paused)
                .containsExactly(user, "Work", "https://93.184.216.34/dav/work/", "me", false);
        assertThat(stored.password()).isNotEqualTo("secret");
        assertThat(context.callInTenant(tenantId, () -> encryption.decrypt(stored.password()))).isEqualTo("secret");
        assertThat(stored.toString()).doesNotContain("secret").doesNotContain("93.184");
        mockMvc.perform(member(user, get(PATH + "/{id}", tenantId, id)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(content().string(not(containsString("secret"))))
                .andExpect(jsonPath("$.kind").value("APPOINTMENT"))
                .andExpect(jsonPath("$.passwordSet").value(true))
                .andExpect(jsonPath("$.audit.createdBy").value(user));
    }

    @Test
    void thatAnInvalidTargetOrAHostThatIsNotPublicShouldResultIntoBadRequest() throws Exception {
        // when / then
        for (var url : List.of("", "http://93.184.216.34/cal/", "https://me@93.184.216.34/cal/", "https://10.0.0.7/cal/",
                "not a url", "https:///cal", "https://unknown.invalid/cal/")) {
            mockMvc.perform(member(user, post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON)
                            .content(CREATE.replace("\" https://93.184.216.34/dav/work/ \"", "\"" + url + "\"")))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(member(user, post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE.replace(" Work ", " ")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatASecondTargetForTheSameKindShouldResultIntoConflictButAnotherMemberMayHaveOne() throws Exception {
        // given
        create(user, CREATE);

        // when / then
        mockMvc.perform(member(user, post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON).content(CREATE))
                .andExpect(status().isConflict());
        create(user, CREATE.replace("APPOINTMENT", "TASK"));
        create(UUID.randomUUID().toString(), CREATE);
    }

    @Test
    void thatListingShouldResultIntoTheTargetsOfTheMemberByNameAndNobodyElsesCanBeSeenOrChanged() throws Exception {
        // given
        var mine = create(user, CREATE);
        create(user, CREATE.replace("APPOINTMENT", "TASK").replace(" Work ", "Another"));
        var other = create(UUID.randomUUID().toString(), CREATE);

        // when / then
        mockMvc.perform(member(user, get(PATH, tenantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].name").value("Another"))
                .andExpect(jsonPath("$.items[1].id").value(mine.toString()));
        mockMvc.perform(member(user, get(PATH + "/{id}", tenantId, other))).andExpect(status().isNotFound());
        mockMvc.perform(member(user, delete(PATH + "/{id}", tenantId, other))).andExpect(status().isNotFound());
        mockMvc.perform(member(user, post(PATH + "/{id}/test", tenantId, other))).andExpect(status().isNotFound());
    }

    @Test
    void thatUpdatingShouldKeepThePasswordWithoutANewOneAndRejectAStaleVersionAndABadAddress() throws Exception {
        // given
        var id = create(user, CREATE);
        var update = """
                {"name": "Renamed", "url": "https://93.184.216.34/other/", "username": "you", "paused": true,
                 "version": %d%s}""";

        // when / then
        mockMvc.perform(member(user, put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                        .content(update.formatted(0, ", \"password\": \" \"")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed"))
                .andExpect(jsonPath("$.paused").value(true))
                .andExpect(jsonPath("$.passwordSet").value(true));
        var kept = context.callInTenant(tenantId, () -> repository.findById(id)).orElseThrow();
        assertThat(context.callInTenant(tenantId, () -> encryption.decrypt(kept.password()))).isEqualTo("secret");
        mockMvc.perform(member(user, put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                        .content(update.formatted(0, "")))
                .andExpect(status().isConflict());
        mockMvc.perform(member(user, put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                        .content(update.formatted(kept.version(), ", \"password\": \"new\"")))
                .andExpect(status().isOk());
        var changed = context.callInTenant(tenantId, () -> repository.findById(id)).orElseThrow();
        assertThat(context.callInTenant(tenantId, () -> encryption.decrypt(changed.password()))).isEqualTo("new");
        mockMvc.perform(member(user, put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                        .content(update.formatted(changed.version(), "").replace("true", "false")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paused").value(false));
        var resumed = context.callInTenant(tenantId, () -> repository.findById(id)).orElseThrow();
        mockMvc.perform(member(user, put(PATH + "/{id}", tenantId, id)).contentType(MediaType.APPLICATION_JSON)
                        .content(update.formatted(resumed.version(), "").replace("https://93.184.216.34/other/", "http://x/")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void thatTestingATargetShouldResultIntoSuccessOrTheReasonOfTheFailure() throws Exception {
        // given
        var id = create(user, CREATE);

        // when / then
        mockMvc.perform(member(user, post(PATH + "/{id}/test", tenantId, id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        doThrow(new TargetFailureException("The server of Work answered with status 401", true)).when(client).check(any());
        mockMvc.perform(member(user, post(PATH + "/{id}/test", tenantId, id)))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("The server of Work answered with status 401"));
    }

    @Test
    void thatAGitTargetShouldTakeNotesAndBeTestedAndNoOtherTypeShouldTakeThem() throws Exception {
        // given
        var git = CREATE.replace("\"kind\": \"APPOINTMENT\"", "\"type\": \"MARKDOWN_GIT\", \"kind\": \"NOTE\"");

        // when
        var id = create(user, git);

        // then
        mockMvc.perform(member(user, get(PATH + "/{id}", tenantId, id)))
                .andExpect(jsonPath("$.type").value("MARKDOWN_GIT"))
                .andExpect(jsonPath("$.kind").value("NOTE"));
        mockMvc.perform(member(user, post(PATH + "/{id}/test", tenantId, id))).andExpect(jsonPath("$.success").value(true));
        verify(gitClient).check(any());
        doThrow(new TargetFailureException("refused", true)).when(gitClient).check(any());
        mockMvc.perform(member(user, post(PATH + "/{id}/test", tenantId, id))).andExpect(jsonPath("$.success").value(false));
        for (var body : List.of(CREATE.replace("APPOINTMENT", "NOTE"), git.replace("NOTE", "TASK"),
                git.replace("\"url\": \" https://93.184.216.34/dav/work/ \", ", ""))) {
            mockMvc.perform(member(user, post(PATH, tenantId)).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void thatADeletedTargetShouldBeGone() throws Exception {
        // given
        var id = create(user, CREATE);

        // when
        mockMvc.perform(member(user, delete(PATH + "/{id}", tenantId, id))).andExpect(status().isNoContent());

        // then
        mockMvc.perform(member(user, get(PATH + "/{id}", tenantId, id))).andExpect(status().isNotFound());
    }

    private UUID create(String member, String body) throws Exception {
        var response = mockMvc.perform(member(member, post(PATH, tenantId))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(response.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1"));
    }

    private MockHttpServletRequestBuilder member(String sub, MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(sub)
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }
}
