package de.kirchrath.andy.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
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
import org.springframework.ai.chat.client.ChatClient;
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
import de.kirchrath.andy.analysis.outbound.AiTestClient;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class AiSettingIntegrationTest {

    private static final String PATH = "/t/{tenantId}/settings/ai";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private de.kirchrath.andy.analysis.api.TenantChatModels tenantChatModels;

    @Autowired
    private TenantEncryption encryption;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private AiTestClient aiTestClient;

    private UUID tenantId;
    private UUID ownerId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        ownerId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatATenantWithoutSettingShouldResultIntoNotFound() throws Exception {
        // given / when / then
        mockMvc.perform(as("OWNER", get(PATH, tenantId))).andExpect(status().isNotFound());
        mockMvc.perform(as("OWNER", post(PATH + "/test", tenantId))).andExpect(status().isNotFound());
    }

    @Test
    void thatAnOwnerSavingASettingShouldResultIntoTheSettingWithAnEncryptedApiKeyThatIsNeverShown() throws Exception {
        // given / when
        mockMvc.perform(save("""
                        {"type": "ANTHROPIC", "model": " claude-test ", "baseUrl": " ", "apiKey": "sk-secret"}"""))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("sk-secret"))))
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.type").value("ANTHROPIC"))
                .andExpect(jsonPath("$.model").value("claude-test"))
                .andExpect(jsonPath("$.baseUrl").doesNotExist())
                .andExpect(jsonPath("$.apiKeySet").value(true))
                .andExpect(jsonPath("$.ollamaAllowed").value(false))
                .andExpect(jsonPath("$.askMaxToolCalls").value(6))
                .andExpect(jsonPath("$.askMaxResults").value(20))
                .andExpect(jsonPath("$.audit.lastModifiedBy").value(ownerId.toString()));

        // then
        var stored = storedApiKey();
        assertThat(stored).startsWith("1:").doesNotContain("sk-secret");
        assertThat(context.callInTenant(tenantId, () -> encryption.decrypt(stored))).isEqualTo("sk-secret");
        mockMvc.perform(as("OWNER", get(PATH, tenantId)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("sk-secret"))))
                .andExpect(jsonPath("$.apiKeySet").value(true));
    }

    @Test
    void thatTheLimitsOfTheQuestionsShouldBeSetKeptAndValidatedAndGiveTheChatModelOfTheTenant() throws Exception {
        // given
        assertThat(context.callInTenant(tenantId, () -> tenantChatModels.current())).isEmpty();

        // when
        mockMvc.perform(save("""
                {"type": "ANTHROPIC", "model": "claude", "apiKey": "sk-1", "askMaxToolCalls": 3, "askMaxResults": 5}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.askMaxToolCalls").value(3))
                .andExpect(jsonPath("$.askMaxResults").value(5));
        mockMvc.perform(save("""
                {"type": "ANTHROPIC", "model": "claude2"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.askMaxToolCalls").value(3))
                .andExpect(jsonPath("$.askMaxResults").value(5));
        mockMvc.perform(save("""
                {"type": "ANTHROPIC", "model": "claude", "apiKey": "sk-1", "askMaxToolCalls": 0}""")).andExpect(status().isBadRequest());
        mockMvc.perform(save("""
                {"type": "ANTHROPIC", "model": "claude", "apiKey": "sk-1", "askMaxResults": 101}""")).andExpect(status().isBadRequest());

        // then
        var chat = context.callInTenant(tenantId, () -> tenantChatModels.current()).orElseThrow();
        assertThat(chat.model()).isNotNull();
        assertThat(chat.maxToolCalls()).isEqualTo(3);
        assertThat(chat.maxResults()).isEqualTo(5);
    }

    @Test
    void thatSavingWithoutApiKeyShouldResultIntoTheKeySetBeforeAndTheNewProvider() throws Exception {
        // given
        mockMvc.perform(save("""
                {"type": "OPENAI", "model": "gpt", "apiKey": "sk-first"}""")).andExpect(status().isOk());
        var first = storedApiKey();

        // when
        mockMvc.perform(save("""
                        {"type": "OPENAI", "model": "gpt-next", "baseUrl": "https://localhost", "apiKey": "sk-other"}"""))
                .andExpect(status().isBadRequest());
        mockMvc.perform(save("""
                        {"type": "ANTHROPIC", "model": "claude", "apiKey": " "}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("ANTHROPIC"))
                .andExpect(jsonPath("$.audit.version").value(1));

        // then
        assertThat(storedApiKey()).isEqualTo(first);
    }

    @Test
    void thatOllamaOfATenantTheOperatorAllowedShouldResultIntoAnAddressOfItsOwnChoice() throws Exception {
        // given
        context.runGlobal(() -> jdbcClient.sql("UPDATE tenant SET ollama_allowed = TRUE WHERE id = ?").param(tenantId).update());

        // when / then
        mockMvc.perform(save("""
                        {"type": "OLLAMA", "model": "llama3", "baseUrl": "http://nas.local:11434"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ollamaAllowed").value(true))
                .andExpect(jsonPath("$.baseUrl").value("http://nas.local:11434"));
    }

    @Test
    void thatAddressesTheServerMayNotCallShouldResultIntoBadRequest() throws Exception {
        // given / when / then
        for (var body : List.of(
                """
                {"type": "OLLAMA", "model": "llama3"}""",
                """
                {"type": "OLLAMA", "model": "llama3", "baseUrl": "http://localhost:11434"}""",
                """
                {"type": "OPENAI", "model": "gpt", "baseUrl": "https://localhost"}""",
                """
                {"type": "OPENAI", "model": "gpt", "baseUrl": "https://127.0.0.1"}""")) {
            mockMvc.perform(save(body)).andExpect(status().isBadRequest());
        }
        mockMvc.perform(as("OWNER", get(PATH, tenantId))).andExpect(status().isNotFound());
    }

    @Test
    void thatAnInvalidSettingShouldResultIntoBadRequest() throws Exception {
        // given / when / then
        mockMvc.perform(save("""
                {"type": "ANTHROPIC", "model": " "}""")).andExpect(status().isBadRequest());
        mockMvc.perform(save("""
                {"model": "claude"}""")).andExpect(status().isBadRequest());
        mockMvc.perform(save("""
                {"type": "UNKNOWN", "model": "claude"}""")).andExpect(status().isBadRequest());
    }

    @Test
    void thatTestingTheSettingShouldResultIntoTheAnswerOrWhyThereWasNone() throws Exception {
        // given
        mockMvc.perform(save("""
                {"type": "ANTHROPIC", "model": "claude", "apiKey": "sk-secret"}""")).andExpect(status().isOk());
        when(aiTestClient.ask(any(ChatClient.class), anyString(), any())).thenReturn("OK");

        // when / then
        mockMvc.perform(as("OWNER", post(PATH + "/test", tenantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.message").value("OK"));
        when(aiTestClient.ask(any(ChatClient.class), anyString(), any()))
                .thenThrow(new IllegalStateException("No answer within 20 seconds"));
        mockMvc.perform(as("OWNER", post(PATH + "/test", tenantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.message").value("No answer within 20 seconds"));
    }

    @Test
    void thatTestingASettingWithoutApiKeyShouldResultIntoTheAnswerOfTheProvider() throws Exception {
        // given
        mockMvc.perform(save("""
                {"type": "ANTHROPIC", "model": "claude"}""")).andExpect(status().isOk());
        when(aiTestClient.ask(any(ChatClient.class), anyString(), any())).thenReturn("OK");

        // when / then
        mockMvc.perform(as("OWNER", post(PATH + "/test", tenantId)))
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.message").value("OK"));
    }

    @Test
    void thatTestingASettingWhoseAddressIsNoLongerAllowedShouldResultIntoWhyNot() throws Exception {
        // given
        context.callInTenant(tenantId, () -> jdbcClient.sql("""
                INSERT INTO ai_setting (id, type, base_url, model, created_date, last_modified_date, created_by,
                    last_modified_by, version)
                VALUES (?, 'OLLAMA', 'http://localhost:11434', 'llama3', now(), now(), 'system', 'system', 0)""")
                .param(UUID.randomUUID()).update());

        // when / then
        mockMvc.perform(as("OWNER", post(PATH + "/test", tenantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(false));
        mockMvc.perform(as("OWNER", get(PATH, tenantId)))
                .andExpect(jsonPath("$.apiKeySet").value(false))
                .andExpect(jsonPath("$.baseUrl").value("http://localhost:11434"));
    }

    @Test
    void thatAMemberShouldResultIntoForbidden() throws Exception {
        // given
        mockMvc.perform(save("""
                {"type": "ANTHROPIC", "model": "claude"}""")).andExpect(status().isOk());

        // when / then
        mockMvc.perform(as("MEMBER", get(PATH, tenantId))).andExpect(status().isForbidden());
        mockMvc.perform(as("MEMBER", put(PATH, tenantId).contentType(MediaType.APPLICATION_JSON).content("""
                {"type": "OPENAI", "model": "gpt"}"""))).andExpect(status().isForbidden());
        mockMvc.perform(as("MEMBER", post(PATH + "/test", tenantId))).andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder save(String body) {
        return as("OWNER", put(PATH, tenantId).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private MockHttpServletRequestBuilder as(String role, MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(ownerId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", role)))));
    }

    private String storedApiKey() {
        return context.callInTenant(tenantId, () -> jdbcClient.sql("SELECT api_key FROM ai_setting")
                .query(String.class).single());
    }
}
