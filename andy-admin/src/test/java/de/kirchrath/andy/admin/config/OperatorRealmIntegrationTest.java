package de.kirchrath.andy.admin.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.representations.idm.CredentialRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.test.web.servlet.MockMvc;

import de.kirchrath.andy.admin.TestKeycloak;
import de.kirchrath.andy.admin.TestcontainersConfig;

/** Tokens of the operator realm of the stack ({@code swarm/keycloak/andy-admin-realm.json}) against the API. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, OperatorRealmIntegrationTest.IssuerConfig.class})
class OperatorRealmIntegrationTest {

    private static final String PASSWORD = "secret-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestKeycloak testKeycloak;

    @Test
    void thatAnOperatorOfTheRealmShouldResultIntoAccessToTheTenants() throws Exception {
        // given
        var token = tokenOf(account(true));

        // when / then
        mockMvc.perform(get("/tenants").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void thatAnAccountWithoutTheRoleOperatorShouldResultIntoForbidden() throws Exception {
        // given
        var token = tokenOf(account(false));

        // when / then
        mockMvc.perform(get("/tenants").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    private String account(boolean operator) {
        var username = "operator-" + UUID.randomUUID();
        var user = new UserRepresentation();
        user.setUsername(username);
        user.setEmail(username + "@andy.test");
        user.setEmailVerified(true);
        user.setFirstName("First");
        user.setLastName("Last");
        user.setEnabled(true);
        var credential = new CredentialRepresentation();
        credential.setType(CredentialRepresentation.PASSWORD);
        credential.setValue(PASSWORD);
        credential.setTemporary(false);
        user.setCredentials(List.of(credential));
        var realm = testKeycloak.operatorRealm();
        realm.users().create(user).close();
        if (operator) {
            var id = realm.users().searchByUsername(username, true).getFirst().getId();
            realm.users().get(id).roles().realmLevel().add(List.of(realm.roles().get("operator").toRepresentation()));
        }
        return username;
    }

    /** The frontend uses the authorization code flow; the test asks for a token with the password instead. */
    private String tokenOf(String username) {
        var clients = testKeycloak.operatorRealm().clients();
        var client = clients.get(clients.findByClientId(TestKeycloak.OPERATOR_CLIENT).getFirst().getId());
        var representation = client.toRepresentation();
        representation.setDirectAccessGrantsEnabled(true);
        client.update(representation);
        try (var keycloak = KeycloakBuilder.builder()
                .serverUrl(testKeycloak.serverUrl())
                .realm(TestKeycloak.OPERATOR_REALM)
                .clientId(TestKeycloak.OPERATOR_CLIENT)
                .username(username)
                .password(PASSWORD)
                .build()) {
            return keycloak.tokenManager().getAccessTokenString();
        }
    }

    static class IssuerConfig {

        @Bean
        DynamicPropertyRegistrar operatorIssuer(TestKeycloak testKeycloak) {
            return registry -> registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri",
                    testKeycloak::operatorIssuer);
        }
    }
}
