package de.kirchrath.andy.admin;

import java.util.Map;

import org.keycloak.admin.client.resource.RealmResource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.utility.DockerImageName;

import dasniko.testcontainers.keycloak.KeycloakContainer;

/**
 * Keycloak with the realms of the stack ({@code swarm/keycloak/andy-realm.json}, {@code andy-admin-realm.json}) and
 * GreenMail as its SMTP server, so that the tests use exactly the mapper, user profile, clients and roles of the stack.
 */
public final class TestKeycloak {

    public static final String REALM = "andy";
    public static final String SERVICE_CLIENT = "andy-admin";
    public static final String FRONTEND_CLIENT = "andy-frontend";
    public static final String OPERATOR_REALM = "andy-admin";
    public static final String OPERATOR_CLIENT = "admin-frontend";
    private static final String MAIL_HOST = "greenmail";

    private final Network network = Network.newNetwork();
    private final GenericContainer<?> greenMail = new GenericContainer<>(DockerImageName.parse("greenmail/standalone:2.1.15"))
            .withNetwork(network)
            .withNetworkAliases(MAIL_HOST)
            .withEnv("GREENMAIL_OPTS", "-Dgreenmail.setup.test.all -Dgreenmail.hostname=0.0.0.0 -Dgreenmail.auth.disabled")
            .withExposedPorts(8080);
    private final KeycloakContainer keycloak = new KeycloakContainer("quay.io/keycloak/keycloak:26.8.2")
            .withNetwork(network)
            .withContextPath("/auth")
            .withRealmImportFiles("andy-realm.json", "andy-admin-realm.json");

    public TestKeycloak start() {
        greenMail.start();
        keycloak.start();
        var realm = realm().toRepresentation();
        realm.setSmtpServer(Map.of("host", MAIL_HOST, "port", "3025", "from", "andy@andy.test"));
        realm().update(realm);
        return this;
    }

    public void stop() {
        keycloak.stop();
        greenMail.stop();
        network.close();
    }

    public String serverUrl() {
        return keycloak.getAuthServerUrl();
    }

    /** The issuer of the tokens of the operator realm. */
    public String operatorIssuer() {
        return serverUrl() + "/realms/" + OPERATOR_REALM;
    }

    /** The operator realm as administrator of the master realm. */
    public RealmResource operatorRealm() {
        return keycloak.getKeycloakAdminClient().realm(OPERATOR_REALM);
    }

    /** The realm as administrator of the master realm, to arrange and check the accounts. */
    public RealmResource realm() {
        return keycloak.getKeycloakAdminClient().realm(REALM);
    }

    public String serviceClientSecret() {
        var clients = realm().clients();
        return clients.get(clients.findByClientId(SERVICE_CLIENT).getFirst().getId()).getSecret().getValue();
    }

    /** The base URL of the REST API of GreenMail, e.g. to list the users that received mail. */
    public String greenMailApiUrl() {
        return "http://" + greenMail.getHost() + ":" + greenMail.getMappedPort(8080);
    }
}
