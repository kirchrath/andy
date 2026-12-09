package de.kirchrath.andy.source.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.source.config.SourceProperties;
import de.kirchrath.andy.source.exception.SourceFetchException;

class CaldavClientTest {

    private static final String MULTISTATUS = "<d:multistatus xmlns:d=\"DAV:\" xmlns:c=\"urn:ietf:params:xml:ns:caldav\">%s</d:multistatus>";

    private HttpServer server;
    private final List<Request> requests = new ArrayList<>();
    private Function<Request, Answer> behavior;
    private CaldavClient client;
    private CaldavAccount account;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            var request = new Request(exchange.getRequestMethod(), exchange.getRequestHeaders().getFirst("Authorization"),
                    exchange.getRequestHeaders().getFirst("Depth"),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            requests.add(request);
            var answer = behavior.apply(request);
            var body = answer.body().getBytes(StandardCharsets.UTF_8);
            answer.headers().forEach((name, value) -> exchange.getResponseHeaders().add(name, value));
            exchange.sendResponseHeaders(answer.status(), body.length == 0 ? -1 : body.length);
            if (body.length > 0) {
                exchange.getResponseBody().write(body);
            }
            exchange.close();
        });
        server.start();
        client = new CaldavClient(new SourceProperties(true, 5, 50, 1000, Duration.ofSeconds(5), Duration.ofMinutes(1), Duration.ofHours(1), Duration.ofDays(1), Map.of()));
        account = new CaldavAccount("Work", URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/cal/"), "me",
                "secret");
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void thatTheCalendarShouldBeFoundWithItsCredentials() {
        // given
        behavior = request -> new Answer(207, MULTISTATUS.formatted(""), Map.of());

        // when
        client.check(account);

        // then
        assertThat(requests).hasSize(1);
        assertThat(requests.getFirst().method()).isEqualTo("PROPFIND");
        assertThat(requests.getFirst().authorization()).isEqualTo("Basic bWU6c2VjcmV0");
    }

    @Test
    void thatAnOkAnswerShouldAlsoMeanThatTheCalendarWasFound() {
        // given
        behavior = request -> new Answer(200, "", Map.of());

        // when / then
        client.check(account);
    }

    @Test
    void thatTheXmlParserShouldNotBeUsedIfItCannotBeConfiguredSecurely() throws Exception {
        // given
        var factory = org.mockito.Mockito.mock(javax.xml.parsers.DocumentBuilderFactory.class);
        org.mockito.Mockito.doThrow(new javax.xml.parsers.ParserConfigurationException("no"))
                .when(factory).setFeature(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyBoolean());

        // when / then
        assertThatThrownBy(() -> CaldavClient.secure(factory)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void thatRefusedCredentialsShouldResultIntoAnAuthenticationFailure() {
        // given
        behavior = request -> new Answer(401, "", Map.of());

        // when / then
        assertThatThrownBy(() -> client.check(account)).isInstanceOfSatisfying(SourceFetchException.class,
                e -> assertThat(e.isAuthentication()).isTrue());
    }

    @Test
    void thatAForbiddenCalendarShouldResultIntoAnAuthenticationFailure() {
        // given
        behavior = request -> new Answer(403, "", Map.of());

        // when / then
        assertThatThrownBy(() -> client.sync(account, null)).isInstanceOfSatisfying(SourceFetchException.class,
                e -> assertThat(e.isAuthentication()).isTrue());
    }

    @Test
    void thatAServerErrorShouldResultIntoAFailureThatIsNotAnAuthenticationFailure() {
        // given
        behavior = request -> new Answer(500, "", Map.of());

        // when / then
        assertThatThrownBy(() -> client.check(account)).isInstanceOfSatisfying(SourceFetchException.class,
                e -> assertThat(e.isAuthentication()).isFalse());
    }

    @Test
    void thatARedirectShouldNotBeFollowed() {
        // given
        behavior = request -> new Answer(302, "", Map.of("Location", "http://127.0.0.1:1/internal"));

        // when / then
        assertThatThrownBy(() -> client.check(account)).isInstanceOf(SourceFetchException.class)
                .hasMessageContaining("302");
        assertThat(requests).hasSize(1);
    }

    @Test
    void thatAFirstReadShouldFetchAllEntriesAndTellTheDeletedOnes() {
        // given
        behavior = request -> request.body().contains("sync-collection")
                ? new Answer(207, MULTISTATUS.formatted("""
                        <d:response><d:href>/cal/</d:href></d:response>
                        <d:response><d:href>/cal/a.ics</d:href></d:response>
                        <d:response><d:href>/cal/b.ics</d:href><d:status>HTTP/1.1 404 Not Found</d:status></d:response>
                        <d:response><d:status>HTTP/1.1 404 Not Found</d:status></d:response>
                        <d:sync-token>token-1</d:sync-token>"""), Map.of())
                : new Answer(207, MULTISTATUS.formatted("""
                        <d:response><d:href>/cal/a.ics</d:href><d:propstat><d:prop>
                        <c:calendar-data>BEGIN:VCALENDAR</c:calendar-data></d:prop></d:propstat></d:response>
                        <d:response><d:href>/cal/c.ics</d:href></d:response>
                        <d:response><d:href>/cal/d.ics</d:href><d:status>HTTP/1.1 404 Not Found</d:status><d:propstat><d:prop>
                        <c:calendar-data>GONE</c:calendar-data></d:prop></d:propstat></d:response>
                        <d:response><d:propstat><d:prop><c:calendar-data>X</c:calendar-data></d:prop></d:propstat></d:response>"""),
                        Map.of());

        // when
        var changes = client.sync(account, null);

        // then
        assertThat(changes.syncToken()).isEqualTo("token-1");
        assertThat(changes.full()).isTrue();
        assertThat(changes.changed()).containsExactly(new CalendarResource("/cal/a.ics", "BEGIN:VCALENDAR"));
        assertThat(changes.removed()).containsExactly("/cal/b.ics");
        assertThat(requests.getFirst().body()).contains("<d:sync-token></d:sync-token>");
        assertThat(requests.getLast().body()).contains("<d:href>/cal/a.ics</d:href>").doesNotContain("b.ics");
    }

    @Test
    void thatALaterReadShouldSendTheTokenAndFetchNothingIfNothingChanged() {
        // given
        behavior = request -> new Answer(207, MULTISTATUS.formatted("<d:sync-token>a&amp;b</d:sync-token>"), Map.of());

        // when
        var changes = client.sync(account, "a&b");

        // then
        assertThat(changes.full()).isFalse();
        assertThat(changes.changed()).isEmpty();
        assertThat(requests).hasSize(1);
        assertThat(requests.getFirst().body()).contains("<d:sync-token>a&amp;b</d:sync-token>");
    }

    @Test
    void thatATokenTheServerDoesNotKnowShouldResultIntoAFullRead() {
        // given
        behavior = request -> request.body().contains("<d:sync-token>old</d:sync-token>")
                ? new Answer(403, "<d:error xmlns:d=\"DAV:\"><d:valid-sync-token/></d:error>", Map.of())
                : new Answer(207, MULTISTATUS.formatted("<d:sync-token>new</d:sync-token>"), Map.of());

        // when
        var changes = client.sync(account, "old");

        // then
        assertThat(changes.full()).isTrue();
        assertThat(changes.syncToken()).isEqualTo("new");
        assertThat(requests).hasSize(2);
    }

    @Test
    void thatAServerWithoutSyncTokenShouldResultIntoAFailure() {
        // given
        behavior = request -> new Answer(207, MULTISTATUS.formatted("<d:sync-token/>"), Map.of());

        // when / then
        assertThatThrownBy(() -> client.sync(account, null)).isInstanceOf(SourceFetchException.class)
                .hasMessageContaining("sync-collection");
    }

    @Test
    void thatAnAnswerWithADoctypeShouldNotBeRead() {
        // given
        behavior = request -> new Answer(207, "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><x>&e;</x>", Map.of());

        // when / then
        assertThatThrownBy(() -> client.sync(account, null)).isInstanceOf(SourceFetchException.class)
                .hasMessageContaining("cannot be read");
    }

    @Test
    void thatAnAnswerThatIsNotXmlShouldResultIntoAFailure() {
        // given
        behavior = request -> new Answer(207, "no xml", Map.of());

        // when / then
        assertThatThrownBy(() -> client.sync(account, null)).isInstanceOf(SourceFetchException.class);
    }

    @Test
    void thatATooLargeAnswerShouldResultIntoAFailure() {
        // given
        var huge = "x".repeat(10 * 1024 * 1024 + 1);
        behavior = request -> new Answer(207, huge, Map.of());

        // when / then
        assertThatThrownBy(() -> client.sync(account, null)).isInstanceOf(SourceFetchException.class)
                .hasMessageContaining("too large");
    }

    @Test
    void thatManyEntriesShouldBeFetchedInChunks() {
        // given
        var responses = new StringBuilder();
        for (var i = 0; i < 120; i++) {
            responses.append("<d:response><d:href>/cal/").append(i).append(".ics</d:href></d:response>");
        }
        behavior = request -> request.body().contains("sync-collection")
                ? new Answer(207, MULTISTATUS.formatted(responses + "<d:sync-token>t</d:sync-token>"), Map.of())
                : new Answer(207, MULTISTATUS.formatted(""), Map.of());

        // when
        client.sync(account, null);

        // then
        assertThat(requests).hasSize(4);
    }

    @Test
    void thatAFailingFetchOfTheEntriesShouldResultIntoAFailure() {
        // given
        behavior = request -> request.body().contains("sync-collection")
                ? new Answer(207, MULTISTATUS.formatted(
                        "<d:response><d:href>/cal/a.ics</d:href></d:response><d:sync-token>t</d:sync-token>"), Map.of())
                : new Answer(500, "", Map.of());

        // when / then
        assertThatThrownBy(() -> client.sync(account, null)).isInstanceOf(SourceFetchException.class)
                .hasMessageContaining("500");
    }

    @Test
    void thatAServerThatCannotBeReachedShouldResultIntoAFailure() {
        // given
        server.stop(0);

        // when / then
        assertThatThrownBy(() -> client.check(account)).isInstanceOf(SourceFetchException.class)
                .hasMessageContaining("Connecting to Work failed");
    }

    @Test
    void thatAnInterruptedReadShouldResultIntoAFailureAndKeepTheInterruption() {
        // given
        behavior = request -> new Answer(207, MULTISTATUS.formatted(""), Map.of());
        Thread.currentThread().interrupt();

        // when / then
        try {
            assertThatThrownBy(() -> client.check(account)).isInstanceOf(SourceFetchException.class)
                    .hasMessageContaining("interrupted");
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void thatThePasswordShouldNotBePartOfTheStringForm() {
        // when / then
        assertThat(account.toString()).doesNotContain("secret");
    }

    private record Request(String method, String authorization, String depth, String body) {
    }

    private record Answer(int status, String body, Map<String, String> headers) {
    }
}
