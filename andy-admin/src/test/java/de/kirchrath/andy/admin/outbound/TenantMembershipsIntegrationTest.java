package de.kirchrath.andy.admin.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import de.kirchrath.andy.admin.TestKeycloak;
import de.kirchrath.andy.admin.TestcontainersConfig;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@Import(TestcontainersConfig.class)
class TenantMembershipsIntegrationTest {

    private static final String PASSWORD = "secret-password";

    @Autowired
    private TenantMemberships tenantMemberships;

    @Autowired
    private TestKeycloak testKeycloak;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void thatANewOwnerShouldResultIntoAnAccountWithTheTenantAndAnEmailToSetThePassword() throws Exception {
        // given
        var tenantId = UUID.randomUUID();
        var email = "new-" + UUID.randomUUID() + "@andy.test";

        // when
        tenantMemberships.addOwner(tenantId, email);

        // then
        var user = account(email);
        assertThat(user.getRequiredActions()).contains("UPDATE_PASSWORD");
        assertThat(membershipsOf(user)).containsExactly(new TenantMemberships.Membership(tenantId, "OWNER"));
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(greenMailUsers()).contains(email));
    }

    @Test
    void thatAnOwnerWithAnAccountShouldResultIntoTheTenantNextToTheOtherMemberships() {
        // given
        var other = UUID.randomUUID();
        var tenantId = UUID.randomUUID();
        var email = "member-" + UUID.randomUUID() + "@andy.test";
        createAccount(email, """
                [{"id": "%s", "role": "MEMBER"}, {"id": "%s", "role": "MEMBER"}]""".formatted(other, tenantId));

        // when
        tenantMemberships.addOwner(tenantId, email);

        // then
        assertThat(membershipsOf(account(email))).containsExactly(
                new TenantMemberships.Membership(other, "MEMBER"), new TenantMemberships.Membership(tenantId, "OWNER"));
    }

    @Test
    void thatTheMembershipsShouldResultIntoTheClaimOfTheToken() throws Exception {
        // given
        var tenantId = UUID.randomUUID();
        var email = "token-" + UUID.randomUUID() + "@andy.test";
        createAccount(email, null);
        tenantMemberships.addOwner(tenantId, email);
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
        var claim = payload.get("andy_tenants");
        assertThat(claim.isArray()).isTrue();
        assertThat(claim.get(0).get("id").asString()).isEqualTo(tenantId.toString());
        assertThat(claim.get(0).get("role").asString()).isEqualTo("OWNER");
    }

    @Test
    void thatRemovingATenantShouldResultIntoAccountsWithoutItButWithTheirOtherMemberships() {
        // given
        var other = UUID.randomUUID();
        var tenantId = UUID.randomUUID();
        var both = "both-" + UUID.randomUUID() + "@andy.test";
        var only = "only-" + UUID.randomUUID() + "@andy.test";
        var none = "none-" + UUID.randomUUID() + "@andy.test";
        createAccount(both, """
                [{"id": "%s", "role": "OWNER"}, {"id": "%s", "role": "MEMBER"}]""".formatted(other, tenantId));
        createAccount(only, """
                [{"id": "%s", "role": "OWNER"}]""".formatted(tenantId));
        createAccount(none, null);

        // when
        tenantMemberships.removeTenant(tenantId);

        // then
        assertThat(membershipsOf(account(both))).containsExactly(new TenantMemberships.Membership(other, "OWNER"));
        assertThat(membershipsOf(account(only))).isEmpty();
        assertThat(account(only).isEnabled()).isTrue();
        assertThat(membershipsOf(account(none))).isEmpty();
    }

    @Test
    void thatRemovingATenantShouldResultIntoAccountsWithoutItOnAllPages() {
        // given
        var tenantId = UUID.randomUUID();
        var prefix = "page-" + UUID.randomUUID();
        for (var i = 0; i <= TenantMemberships.PAGE_SIZE; i++) {
            createAccount(prefix + "-" + i + "@andy.test", """
                    [{"id": "%s", "role": "MEMBER"}]""".formatted(tenantId));
        }

        // when
        tenantMemberships.removeTenant(tenantId);

        // then
        var users = testKeycloak.realm().users().search(prefix, 0, 2 * TenantMemberships.PAGE_SIZE, false);
        assertThat(users).hasSize(TenantMemberships.PAGE_SIZE + 1);
        assertThat(users).allSatisfy(user -> assertThat(membershipsOf(user)).isEmpty());
    }

    private void createAccount(String email, String memberships) {
        var user = new UserRepresentation();
        user.setUsername(email);
        user.setEmail(email);
        user.setEmailVerified(true);
        user.setFirstName("First");
        user.setLastName("Last");
        user.setEnabled(true);
        if (memberships != null) {
            user.singleAttribute(TenantMemberships.ATTRIBUTE, memberships);
        }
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

    private List<TenantMemberships.Membership> membershipsOf(UserRepresentation user) {
        var value = user.firstAttribute(TenantMemberships.ATTRIBUTE);
        return value == null ? List.of()
                : List.of(jsonMapper.readValue(value, TenantMemberships.Membership[].class));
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
