package de.kirchrath.andy.source.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.platform.api.OAuthGateway;
import de.kirchrath.andy.platform.api.OAuthApplications;
import de.kirchrath.andy.platform.api.OAuthProperties;
import de.kirchrath.andy.platform.api.OAuthProvider;
import de.kirchrath.andy.source.data.entity.SourceType;
import de.kirchrath.andy.source.exception.InvalidSourceException;
import de.kirchrath.andy.source.exception.SourceFetchException;

class OAuthClientTest {

    private HttpServer server;
    private final List<String> bodies = new ArrayList<>();
    private int status = 200;
    private String answer = "{}";
    private String tokenUrl;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/token", exchange -> {
            bodies.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            var bytes = answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        tokenUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/token";
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private OAuthClient client(Map<String, OAuthProperties.Provider> providers, Map<OAuthProvider, OAuthApplications.OAuthApplication> applications,
            String redirect, String secret) {
        return new OAuthClient(new OAuthGateway(new OAuthProperties(redirect, secret, Duration.ofMinutes(10), providers),
                provider -> Optional.ofNullable(applications.get(provider))));
    }

    private static Map<OAuthProvider, OAuthApplications.OAuthApplication> microsoft() {
        return Map.of(OAuthProvider.MICROSOFT, new OAuthApplications.OAuthApplication("m", "s"));
    }

    private static Map<OAuthProvider, OAuthApplications.OAuthApplication> google(String id, String secret) {
        return Map.of(OAuthProvider.GOOGLE, new OAuthApplications.OAuthApplication(id, secret));
    }

    private OAuthClient client() {
        return client(Map.of("google", new OAuthProperties.Provider(null, tokenUrl, null, null),
                "microsoft", new OAuthProperties.Provider("https://login.test/authorize", tokenUrl, null, null)),
                Map.of(OAuthProvider.GOOGLE, new OAuthApplications.OAuthApplication("g-id", "g-secret"),
                        OAuthProvider.MICROSOFT, new OAuthApplications.OAuthApplication("m-id", "m-secret")),
                "https://andy.test/cb", "s");
    }

    @Test
    void thatTheConsentAddressesShouldNameTheProvidersWithTheirScopes() {
        // given
        var google = client().authorizationUrl(SourceType.MAIL_GMAIL, "st", "me@gmail.com", "verifier").toString();
        var microsoft = client().authorizationUrl(SourceType.MAIL_MICROSOFT, "st", "me@outlook.com", "verifier").toString();
        var defaults = client(Map.of("microsoft", new OAuthProperties.Provider(null, null, null, " ")), microsoft(),
                "https://andy.test/cb", "s").authorizationUrl(SourceType.MAIL_MICROSOFT, "st", "a@b.c", "verifier").toString();
        var tenant = client(Map.of("microsoft", new OAuthProperties.Provider(null, null, null, "contoso")), microsoft(),
                "https://andy.test/cb", "s").authorizationUrl(SourceType.MAIL_MICROSOFT, "st", "a@b.c", "verifier").toString();

        // then
        assertThat(google).startsWith("https://accounts.google.com/o/oauth2/v2/auth?client_id=g-id")
                .contains("state=st", "access_type=offline", "prompt=consent", "scope=https%3A%2F%2Fmail.google.com%2F",
                        "redirect_uri=https%3A%2F%2Fandy.test%2Fcb", "login_hint=me%40gmail.com",
                        "code_challenge=iMnq5o6zALKXGivsnlom_0F5_WYda32GHkxlV7mq7hQ", "code_challenge_method=S256");
        assertThat(microsoft).startsWith("https://login.test/authorize?client_id=m-id").doesNotContain("access_type");
        assertThat(client().authorizationUrl(SourceType.CALENDAR_MICROSOFT, "st", "a@b.c", "verifier").toString())
                .contains("Calendars.Read");
        assertThat(defaults).startsWith("https://login.microsoftonline.com/common/oauth2/v2.0/authorize");
        assertThat(tenant).startsWith("https://login.microsoftonline.com/contoso/oauth2/v2.0/authorize");
    }

    @Test
    void thatTheTokenAddressShouldDefaultToTheOneOfTheProvider() {
        // when / then
        assertThat(OAuthGateway.tokenUrl(OAuthProvider.GOOGLE,
                new OAuthProperties.Provider(null, null, null, null))).isEqualTo("https://oauth2.googleapis.com/token");
        assertThat(OAuthGateway.tokenUrl(OAuthProvider.MICROSOFT,
                new OAuthProperties.Provider(null, null, null, "contoso")))
                .isEqualTo("https://login.microsoftonline.com/contoso/oauth2/v2.0/token");
        assertThat(OAuthGateway.tokenUrl(OAuthProvider.MICROSOFT,
                new OAuthProperties.Provider(null, null, null, null)))
                .isEqualTo("https://login.microsoftonline.com/common/oauth2/v2.0/token");
    }

    @Test
    void thatAMissingSetupShouldResultIntoAnInvalidSource() {
        // when / then
        for (var client : List.of(
                client(null, Map.of(), "https://andy.test/cb", "s"),
                client(Map.of(), Map.of(), "https://andy.test/cb", "s"),
                client(Map.of(), google(" ", "x"), "https://x", "s"),
                client(Map.of(), google(null, "x"), "https://x", "s"),
                client(Map.of(), google("id", "x"), null, "s"),
                client(Map.of(), google("id", "x"), "https://x", null))) {
            assertThatThrownBy(() -> client.authorizationUrl(SourceType.MAIL_GMAIL, "st", "me", "verifier"))
                    .isInstanceOf(InvalidSourceException.class).hasMessageContaining("google");
            assertThatThrownBy(() -> client.refreshToken(SourceType.MAIL_GMAIL, "c", "verifier")).isInstanceOf(InvalidSourceException.class);
            assertThatThrownBy(() -> client.accessToken(SourceType.MAIL_GMAIL, "r")).isInstanceOf(InvalidSourceException.class);
        }
    }

    @Test
    void thatTheCodeShouldBeSwappedForTheRefreshTokenAndTheRefreshTokenForAnAccessToken() {
        // given
        answer = "{\"refresh_token\": \"refresh-1\", \"access_token\": \"access-1\"}";

        // when / then
        assertThat(client().refreshToken(SourceType.MAIL_GMAIL, "the code", "verifier")).isEqualTo("refresh-1");
        assertThat(client().accessToken(SourceType.MAIL_MICROSOFT, "refresh-1")).isEqualTo("access-1");
        assertThat(bodies.get(0)).contains("grant_type=authorization_code", "code=the+code", "client_id=g-id",
                "client_secret=g-secret", "redirect_uri=https%3A%2F%2Fandy.test%2Fcb", "code_verifier=verifier");
        assertThat(bodies.get(1)).contains("grant_type=refresh_token", "refresh_token=refresh-1", "client_id=m-id");
    }

    @Test
    void thatAnApplicationWithoutSecretShouldSendNoSecret() {
        // given
        answer = "{\"refresh_token\": \"refresh-1\"}";
        var publicClient = client(Map.of("google", new OAuthProperties.Provider(null, tokenUrl, null, null)), google("g-id", " "),
                "https://andy.test/cb", "s");
        var noSecret = client(Map.of("google", new OAuthProperties.Provider(null, tokenUrl, null, null)), google("g-id", null),
                "https://andy.test/cb", "s");

        // when
        publicClient.refreshToken(SourceType.MAIL_GMAIL, "c", "verifier");
        noSecret.refreshToken(SourceType.MAIL_GMAIL, "c", "verifier");

        // then
        assertThat(bodies).hasSize(2).allSatisfy(body -> assertThat(body).contains("client_id=g-id").doesNotContain("client_secret"));
    }

    @Test
    void thatAnAnswerWithoutTokensShouldResultIntoAFailure() {
        // given
        answer = "{}";

        // when / then
        assertThatThrownBy(() -> client().refreshToken(SourceType.MAIL_GMAIL, "c", "verifier")).isInstanceOfSatisfying(
                SourceFetchException.class, e -> assertThat(e.isAuthentication()).isTrue());
        assertThatThrownBy(() -> client().accessToken(SourceType.MAIL_GMAIL, "r")).isInstanceOfSatisfying(
                SourceFetchException.class, e -> assertThat(e.isAuthentication()).isFalse());
    }

    @Test
    void thatARefusedTokenShouldBeAnAuthenticationFailureAndAServerErrorNot() {
        // when / then
        for (var refused : List.of(400, 401)) {
            status = refused;
            assertThatThrownBy(() -> client().accessToken(SourceType.MAIL_GMAIL, "r")).isInstanceOfSatisfying(
                    SourceFetchException.class, e -> assertThat(e.isAuthentication()).isTrue());
        }
        status = 503;
        assertThatThrownBy(() -> client().accessToken(SourceType.MAIL_GMAIL, "r")).isInstanceOfSatisfying(
                SourceFetchException.class, e -> assertThat(e.isAuthentication()).isFalse());
    }

    @Test
    void thatAnUnreachableServerShouldResultIntoAFailure() {
        // given
        server.stop(0);

        // when / then
        assertThatThrownBy(() -> client().accessToken(SourceType.MAIL_GMAIL, "r")).isInstanceOf(SourceFetchException.class);
    }

    @Test
    void thatAnInterruptedRequestShouldKeepTheInterruption() {
        // given
        Thread.currentThread().interrupt();

        // when / then
        try {
            assertThatThrownBy(() -> client().accessToken(SourceType.MAIL_GMAIL, "r")).isInstanceOf(SourceFetchException.class)
                    .hasMessageContaining("interrupted");
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }
}
