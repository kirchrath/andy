package de.kirchrath.andy.oauthapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.OAuthApplications;
import de.kirchrath.andy.platform.api.OAuthProvider;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class OAuthApplicationIntegrationTest {

    private static final String PATH = "/t/{tenantId}/settings/oauth";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantEncryption encryption;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private OAuthApplications applications;

    @MockitoBean
    private EventPublisher eventPublisher;

    private UUID tenantId;
    private UUID ownerId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        ownerId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatATenantWithoutApplicationShouldHaveAnEmptyListAndNothingToFind() throws Exception {
        // given / when / then
        mockMvc.perform(as("OWNER", get(PATH, tenantId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());
        assertThat(context.callInTenant(tenantId, () -> applications.find(OAuthProvider.GOOGLE))).isEmpty();
    }

    @Test
    void thatAnOwnerSavingAnApplicationShouldResultIntoAnEncryptedSecretThatIsNeverShown() throws Exception {
        // given / when
        mockMvc.perform(save("{\"clientId\": \" the-id \", \"clientSecret\": \"the-secret\"}"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("the-secret"))))
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.provider").value("GOOGLE"))
                .andExpect(jsonPath("$.clientId").value("the-id"))
                .andExpect(jsonPath("$.clientSecretSet").value(true))
                .andExpect(jsonPath("$.audit.lastModifiedBy").value(ownerId.toString()));

        // then
        var stored = storedSecret();
        assertThat(stored).startsWith("1:").doesNotContain("the-secret");
        mockMvc.perform(as("OWNER", get(PATH, tenantId)))
                .andExpect(content().string(not(containsString("the-secret"))))
                .andExpect(jsonPath("$.items[0].clientId").value("the-id"));
        var found = context.callInTenant(tenantId, () -> applications.find(OAuthProvider.GOOGLE)).orElseThrow();
        assertThat(found.clientId()).isEqualTo("the-id");
        assertThat(found.clientSecret()).isEqualTo("the-secret");
        assertThat(context.callInTenant(tenantId, () -> encryption.decrypt(stored))).isEqualTo("the-secret");
    }

    @Test
    void thatSavingWithoutSecretShouldKeepTheSecretSetBeforeAndAnApplicationWithoutSecretHasNone() throws Exception {
        // given
        mockMvc.perform(save("{\"clientId\": \"first\", \"clientSecret\": \"the-secret\"}")).andExpect(status().isOk());
        var first = storedSecret();

        // when
        mockMvc.perform(save("{\"clientId\": \"second\", \"clientSecret\": \" \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientId").value("second"))
                .andExpect(jsonPath("$.audit.version").value(1));

        // then
        assertThat(storedSecret()).isEqualTo(first);
        mockMvc.perform(delete(PATH + "/GOOGLE", tenantId).with(owner("OWNER"))).andExpect(status().isNoContent());
        mockMvc.perform(save("{\"clientId\": \"desktop\"}"))
                .andExpect(jsonPath("$.clientSecretSet").value(false));
        assertThat(context.callInTenant(tenantId, () -> applications.find(OAuthProvider.GOOGLE)).orElseThrow().clientSecret())
                .isNull();
    }

    @Test
    void thatDeletingTheApplicationShouldRemoveItAndDeletingAnUnknownOneShouldResultIntoNotFound() throws Exception {
        // given
        mockMvc.perform(save("{\"clientId\": \"id\"}")).andExpect(status().isOk());

        // when / then
        mockMvc.perform(delete(PATH + "/GOOGLE", tenantId).with(owner("OWNER"))).andExpect(status().isNoContent());
        mockMvc.perform(delete(PATH + "/GOOGLE", tenantId).with(owner("OWNER"))).andExpect(status().isNotFound());
        mockMvc.perform(as("OWNER", get(PATH, tenantId))).andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void thatAnInvalidApplicationShouldResultIntoBadRequest() throws Exception {
        // given / when / then
        mockMvc.perform(save("{\"clientId\": \" \"}")).andExpect(status().isBadRequest());
        mockMvc.perform(save("{}")).andExpect(status().isBadRequest());
        mockMvc.perform(as("OWNER", put(PATH + "/MICROSOFT", tenantId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientId\": \"id\"}"))).andExpect(status().isBadRequest());
    }

    @Test
    void thatAMemberShouldResultIntoForbidden() throws Exception {
        // given / when / then
        mockMvc.perform(as("MEMBER", get(PATH, tenantId))).andExpect(status().isForbidden());
        mockMvc.perform(as("MEMBER", put(PATH + "/GOOGLE", tenantId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientId\": \"id\"}"))).andExpect(status().isForbidden());
        mockMvc.perform(delete(PATH + "/GOOGLE", tenantId).with(owner("MEMBER"))).andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder save(String body) {
        return as("OWNER", put(PATH + "/GOOGLE", tenantId).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private MockHttpServletRequestBuilder as(String role, MockHttpServletRequestBuilder request) {
        return request.with(owner(role));
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor owner(String role) {
        return jwt().jwt(token -> token.subject(ownerId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", role))));
    }

    private String storedSecret() {
        return context.callInTenant(tenantId, () -> jdbcClient.sql("SELECT client_secret FROM oauth_application")
                .query(String.class).single());
    }
}
