package de.kirchrath.andy.target.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.target.config.TargetProperties;
import de.kirchrath.andy.target.exception.TargetFailureException;

class CaldavTargetClientTest {

    private final AtomicInteger status = new AtomicInteger(207);
    private HttpServer server;
    private String authorization;
    private String ifMatch;
    private String path;
    private String method;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            authorization = exchange.getRequestHeaders().getFirst("Authorization");
            ifMatch = exchange.getRequestHeaders().getFirst("If-Match");
            path = exchange.getRequestURI().getPath();
            method = exchange.getRequestMethod();
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(status.get(), -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private CaldavTargetAccount account() {
        return new CaldavTargetAccount("Work", URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/cal/"),
                "me", "secret");
    }

    private CaldavTargetClient client() {
        return new CaldavTargetClient(new TargetProperties(Duration.ofSeconds(5), false, 50, Duration.ofMinutes(1), Duration.ofHours(1), "https://andy.test"));
    }

    @Test
    void thatACalendarThatAnswersShouldBeChecked() {
        // when / then
        assertThatCode(() -> client().check(account())).doesNotThrowAnyException();
        assertThat(authorization).isEqualTo("Basic bWU6c2VjcmV0");
        status.set(200);
        assertThatCode(() -> client().check(account())).doesNotThrowAnyException();
        assertThat(account().toString()).doesNotContain("secret");
    }

    @Test
    void thatARefusedSignInShouldBeToldApartFromOtherFailures() {
        // when / then
        status.set(401);
        assertThatThrownBy(() -> client().check(account()))
                .isInstanceOfSatisfying(TargetFailureException.class, e -> assertThat(e.isAuthentication()).isTrue());
        status.set(403);
        assertThatThrownBy(() -> client().check(account()))
                .isInstanceOfSatisfying(TargetFailureException.class, e -> assertThat(e.isAuthentication()).isTrue());
        status.set(500);
        assertThatThrownBy(() -> client().check(account())).hasMessageContaining("status 500")
                .isInstanceOfSatisfying(TargetFailureException.class, e -> assertThat(e.isAuthentication()).isFalse());
    }

    @Test
    void thatAnUnreachableServerShouldResultIntoAFailure() {
        // given
        var account = account();
        server.stop(0);

        // when / then
        assertThatThrownBy(() -> client().check(account)).isInstanceOf(TargetFailureException.class)
                .hasMessageContaining("failed");
    }

    @Test
    void thatAnInterruptedCheckShouldKeepTheInterruption() {
        // given
        Thread.currentThread().interrupt();

        // when / then
        try {
            assertThatThrownBy(() -> client().check(account())).isInstanceOf(TargetFailureException.class)
                    .hasMessageContaining("interrupted");
        } finally {
            assertThat(Thread.interrupted()).isTrue();
        }
    }

    @Test
    void thatAnEntryShouldBeWrittenUnderItsIdAndAnUpdateShouldOnlyReplaceAnExistingOne() {
        // given
        var id = UUID.randomUUID();
        status.set(201);

        // when / then
        assertThat(client().put(account(), id, "BEGIN", false)).isTrue();
        assertThat(method).isEqualTo("PUT");
        assertThat(path).isEqualTo("/cal/" + id + ".ics");
        assertThat(ifMatch).isNull();
        status.set(204);
        assertThat(client().put(account(), id, "BEGIN", true)).isTrue();
        assertThat(ifMatch).isEqualTo("*");
        status.set(200);
        assertThat(client().put(account(), id, "BEGIN", true)).isTrue();
    }

    @Test
    void thatAnEntryShouldBeDeletedAndOneThatIsGoneAlreadyShouldDoNoHarm() {
        // given
        var id = UUID.randomUUID();

        // when / then
        status.set(204);
        client().delete(account(), id);
        assertThat(method).isEqualTo("DELETE");
        assertThat(path).isEqualTo("/cal/" + id + ".ics");
        assertThat(authorization).startsWith("Basic ");
        status.set(404);
        client().delete(new CaldavTargetAccount("Work", URI.create(account().url().toString().replaceAll("/$", "")), "me", "x"), id);
        assertThat(path).isEqualTo("/cal/" + id + ".ics");
        status.set(403);
        assertThatThrownBy(() -> client().delete(account(), id)).isInstanceOfSatisfying(TargetFailureException.class,
                e -> assertThat(e.isAuthentication()).isTrue());
    }

    @Test
    void thatAnEntryDeletedInTheCalendarShouldBeToldOnUpdate() {
        // given
        var id = UUID.randomUUID();
        var slashless = new CaldavTargetAccount("Work", URI.create(account().url().toString().replaceAll("/$", "")), "me", "x");

        // when / then
        status.set(412);
        assertThat(client().put(slashless, id, "BEGIN", true)).isFalse();
        assertThat(path).isEqualTo("/cal/" + id + ".ics");
        status.set(404);
        assertThat(client().put(account(), id, "BEGIN", true)).isFalse();
        assertThatThrownBy(() -> client().put(account(), id, "BEGIN", false)).isInstanceOf(TargetFailureException.class);
        status.set(500);
        assertThatThrownBy(() -> client().put(account(), id, "BEGIN", true)).hasMessageContaining("status 500");
    }
}
