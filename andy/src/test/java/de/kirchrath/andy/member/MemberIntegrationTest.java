package de.kirchrath.andy.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestKeycloak;
import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class MemberIntegrationTest {

    private static final String PASSWORD = "secret-password";
    private static final String ATTRIBUTE = "andy_tenants";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TestKeycloak testKeycloak;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private JsonMapper jsonMapper;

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
    void thatAnOwnerInvitingANewPersonShouldResultIntoAnAccountWithTheTenantAnEmailAndAnInvitedMember()
            throws Exception {
        // given
        var email = "new-" + UUID.randomUUID() + "@andy.test";

        // when
        var answer = mockMvc.perform(invite(email.toUpperCase(), owner()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        // then
        var id = jsonMapper.readTree(answer).get("id").asString();
        var account = account(email);
        assertThat(account.getId()).isEqualTo(id);
        assertThat(auditors(UUID.fromString(id))).containsExactly(ownerId.toString(), ownerId.toString());
        assertThat(membershipsOf(account)).containsExactly(Map.of("id", tenantId.toString(), "role", "MEMBER"));
        assertThat(account.getRequiredActions()).contains("UPDATE_PASSWORD");
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(greenMailUsers()).contains(email));
        mockMvc.perform(owner(get("/t/{tenantId}/members", tenantId)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].email", id).value(email))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].role", id).value("MEMBER"))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].status", id).value("INVITED"))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].firstName", id).isEmpty());
    }

    @Test
    void thatAnOwnerInvitingAnExistingAccountShouldResultIntoAnotherMembershipWithoutEmail() throws Exception {
        // given
        var other = UUID.randomUUID();
        var email = "existing-" + UUID.randomUUID() + "@andy.test";
        createAccount(email, """
                [{"id": "%s", "role": "OWNER"}]""".formatted(other));

        // when
        mockMvc.perform(invite(email, owner())).andExpect(status().isCreated());

        // then
        var account = account(email);
        assertThat(membershipsOf(account)).containsExactly(
                Map.of("id", other.toString(), "role", "OWNER"),
                Map.of("id", tenantId.toString(), "role", "MEMBER"));
        assertThat(account.getRequiredActions()).isEmpty();
        assertThat(greenMailUsers()).doesNotContain(email);
    }

    @Test
    void thatInvitingAMemberOrInvitedPersonAgainShouldResultIntoConflict() throws Exception {
        // given
        var invited = "twice-" + UUID.randomUUID() + "@andy.test";
        mockMvc.perform(invite(invited, owner())).andExpect(status().isCreated());
        var memberWithoutAccess = "member-" + UUID.randomUUID() + "@andy.test";
        createAccount(memberWithoutAccess, """
                [{"id": "%s", "role": "MEMBER"}]""".formatted(tenantId));

        // when / then
        mockMvc.perform(invite(invited, owner())).andExpect(status().isConflict());
        mockMvc.perform(invite(memberWithoutAccess, owner())).andExpect(status().isConflict());
        assertThat(membershipsOf(account(memberWithoutAccess))).hasSize(1);
    }

    @Test
    void thatAMemberInvitingShouldResultIntoForbidden() throws Exception {
        // given
        var email = "forbidden-" + UUID.randomUUID() + "@andy.test";

        // when / then
        mockMvc.perform(invite(email, as(UUID.randomUUID(), "MEMBER", "member@andy.test")))
                .andExpect(status().isForbidden());
        assertThat(testKeycloak.realm().users().searchByEmail(email, true)).isEmpty();
    }

    @Test
    void thatAnInvalidEmailShouldResultIntoBadRequest() throws Exception {
        // given / when / then
        mockMvc.perform(invite("no-email", owner())).andExpect(status().isBadRequest());
        mockMvc.perform(invite(" ", owner())).andExpect(status().isBadRequest());
    }

    @Test
    void thatTheFirstAccessOfAnInvitedMemberShouldResultIntoAnActiveMemberWithTheNamesOfTheToken() throws Exception {
        // given
        var email = "first-" + UUID.randomUUID() + "@andy.test";
        var id = UUID.fromString(jsonMapper.readTree(mockMvc.perform(invite(email, owner()))
                .andReturn().getResponse().getContentAsString()).get("id").asString());

        // when
        mockMvc.perform(member(get("/t/{tenantId}/members", tenantId), id, "MEMBER", email, "Mia", "Muster"))
                .andExpect(status().isOk());

        // then
        mockMvc.perform(owner(get("/t/{tenantId}/members", tenantId)))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].status", id).value("ACTIVE"))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].firstName", id).value("Mia"))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].lastName", id).value("Muster"));
    }

    @Test
    void thatAccessesShouldResultIntoMembersAsTheTokenShowsThemAndNoChangeWithoutNews() throws Exception {
        // given
        var id = UUID.randomUUID();

        // when
        mockMvc.perform(member(get("/t/{tenantId}/members", tenantId), id, "OWNER", "a@andy.test", "Ann", "A"));
        var first = version(id);
        mockMvc.perform(member(get("/t/{tenantId}/members", tenantId), id, "OWNER", "a@andy.test", "Ann", "A"));
        var unchanged = version(id);
        mockMvc.perform(member(get("/t/{tenantId}/members", tenantId), id, "MEMBER", "b@andy.test", "Anna", "B"));

        // then
        assertThat(unchanged).isEqualTo(first);
        assertThat(auditors(id)).containsExactly(id.toString(), id.toString());
        assertThat(version(id)).isGreaterThan(first);
        mockMvc.perform(owner(get("/t/{tenantId}/members", tenantId)))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].email", id).value("b@andy.test"))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].firstName", id).value("Anna"))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].role", id).value("MEMBER"))
                .andExpect(jsonPath("$.items[?(@.id == '%s')].status", id).value("ACTIVE"));
    }

    @Test
    void thatListingMembersShouldResultIntoPagesSortedByEmail() throws Exception {
        // given
        for (var name : List.of("c", "a", "b")) {
            mockMvc.perform(member(get("/t/{tenantId}/members", tenantId), UUID.randomUUID(), "MEMBER",
                    name + "@andy.test", null, null));
        }

        // when / then
        mockMvc.perform(owner(get("/t/{tenantId}/members", tenantId)).param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items[0].email").value("a@andy.test"))
                .andExpect(jsonPath("$.items[1].email").value("b@andy.test"));
    }

    @Test
    void thatANonMemberShouldResultIntoNotFound() throws Exception {
        // given
        var foreign = jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
                .claim(ATTRIBUTE, List.of(Map.of("id", UUID.randomUUID().toString(), "role", "OWNER"))));

        // when / then
        mockMvc.perform(get("/t/{tenantId}/members", tenantId).with(foreign)).andExpect(status().isNotFound());
    }

    @Test
    void thatATokenOfTheRealmShouldResultIntoTheClaimsTheMemberListIsBuiltFrom() throws Exception {
        // given
        var email = "token-" + UUID.randomUUID() + "@andy.test";
        createAccount(email, """
                [{"id": "%s", "role": "MEMBER"}]""".formatted(tenantId));
        allowPasswordGrant();

        // when
        var token = KeycloakBuilder.builder()
                .serverUrl(testKeycloak.serverUrl())
                .realm(TestKeycloak.REALM)
                .clientId(TestKeycloak.FRONTEND_CLIENT)
                .username(email)
                .password(PASSWORD)
                .build()
                .tokenManager()
                .getAccessTokenString();

        // then
        var payload = jsonMapper.readTree(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
        assertThat(payload.get("sub").asString()).isEqualTo(account(email).getId());
        assertThat(payload.get("email").asString()).isEqualTo(email);
        assertThat(payload.get("given_name").asString()).isEqualTo("First");
        assertThat(payload.get("family_name").asString()).isEqualTo("Last");
        assertThat(payload.get(ATTRIBUTE).get(0).get("id").asString()).isEqualTo(tenantId.toString());
    }

    private MockHttpServletRequestBuilder invite(String email, UnaryOperator<MockHttpServletRequestBuilder> as) {
        return as.apply(post("/t/{tenantId}/members", tenantId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\"}".formatted(email)));
    }

    private UnaryOperator<MockHttpServletRequestBuilder> owner() {
        return as(ownerId, "OWNER", "owner@andy.test");
    }

    private MockHttpServletRequestBuilder owner(MockHttpServletRequestBuilder request) {
        return owner().apply(request);
    }

    private UnaryOperator<MockHttpServletRequestBuilder> as(UUID id, String role, String email) {
        return request -> member(request, id, role, email, "Olga", "Owner");
    }

    private MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request, UUID id, String role,
            String email, String firstName, String lastName) {
        return request.with(jwt().jwt(token -> {
            token.subject(id.toString()).claim(ATTRIBUTE, List.of(Map.of("id", tenantId.toString(), "role", role)));
            token.claim("email", email);
            if (firstName != null) {
                token.claim("given_name", firstName).claim("family_name", lastName);
            }
        }));
    }

    private List<String> auditors(UUID id) {
        return context.callInTenant(tenantId, () -> jdbcClient
                .sql("SELECT created_by, last_modified_by FROM member WHERE id = ?")
                .param(id)
                .query((rs, row) -> List.of(rs.getString(1), rs.getString(2)))
                .single());
    }

    private long version(UUID id) {
        return context.callInTenant(tenantId, () -> jdbcClient.sql("SELECT version FROM member WHERE id = ?")
                .param(id).query(Long.class).single());
    }

    private void createAccount(String email, String memberships) {
        var user = new UserRepresentation();
        user.setUsername(email);
        user.setEmail(email);
        user.setEmailVerified(true);
        user.setFirstName("First");
        user.setLastName("Last");
        user.setEnabled(true);
        user.singleAttribute(ATTRIBUTE, memberships);
        var credential = new CredentialRepresentation();
        credential.setType(CredentialRepresentation.PASSWORD);
        credential.setValue(PASSWORD);
        credential.setTemporary(false);
        user.setCredentials(List.of(credential));
        testKeycloak.realm().users().create(user).close();
    }

    private UserRepresentation account(String email) {
        var users = testKeycloak.realm().users();
        return users.get(users.searchByEmail(email, true).getFirst().getId()).toRepresentation();
    }

    private List<Map<String, String>> membershipsOf(UserRepresentation user) {
        return jsonMapper.readValue(user.firstAttribute(ATTRIBUTE), new TypeReference<>() {
        });
    }

    /** The frontend uses the authorization code flow; the test asks for a token with the password instead. */
    private void allowPasswordGrant() {
        var clients = testKeycloak.realm().clients();
        var client = clients.get(clients.findByClientId(TestKeycloak.FRONTEND_CLIENT).getFirst().getId());
        var representation = client.toRepresentation();
        representation.setDirectAccessGrantsEnabled(true);
        client.update(representation);
    }

    private String greenMailUsers() throws Exception {
        try (var http = HttpClient.newHttpClient()) {
            return http.send(HttpRequest.newBuilder(URI.create(testKeycloak.greenMailApiUrl() + "/api/user")).build(),
                    HttpResponse.BodyHandlers.ofString()).body();
        }
    }
}
