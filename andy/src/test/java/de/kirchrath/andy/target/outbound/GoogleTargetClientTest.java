package de.kirchrath.andy.target.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.platform.api.OAuthProperties;
import de.kirchrath.andy.target.config.TargetProperties;
import de.kirchrath.andy.target.data.entity.TargetType;
import de.kirchrath.andy.target.dto.TargetElement;
import de.kirchrath.andy.target.exception.TargetFailureException;

class GoogleTargetClientTest {

    private static final UUID ID = UUID.fromString("0ebc049a-26c9-4da6-a46c-faf75d297635");
    private static final String HEX = "0ebc049a26c94da6a46cfaf75d297635";
    private static final OffsetDateTime START = OffsetDateTime.parse("2026-12-24T10:30:00+01:00");

    private final AtomicInteger status = new AtomicInteger(200);
    private final AtomicReference<String> answer = new AtomicReference<>("{}");
    private final List<String> requests = new ArrayList<>();
    private final List<Integer> statuses = new ArrayList<>();
    private HttpServer server;
    private String authorization;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            authorization = exchange.getRequestHeaders().getFirst("Authorization");
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath() + "\n"
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            var code = statuses.isEmpty() ? status.get() : statuses.remove(0);
            var bytes = answer.get().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(code, bytes.length == 0 ? -1 : bytes.length);
            if (bytes.length > 0) {
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private GoogleTargetClient client() {
        var google = new OAuthProperties.Provider("id", "secret", null, null, "http://127.0.0.1:" + server.getAddress().getPort(),
                null);
        return new GoogleTargetClient(new TargetProperties(Duration.ofSeconds(5), false, 50, Duration.ofMinutes(1),
                Duration.ofHours(1), "https://andy.test"), new OAuthProperties(null, null, null, Map.of("google", google)));
    }

    private static TargetElement event(boolean allDay, OffsetDateTime end, String link, String location, boolean cancelled) {
        return new TargetElement(ID, 3, "Dentist", "Bring the card", link, START, end, allDay, location, cancelled, null,
                null, false, null, List.of(), false, false);
    }

    private static TargetElement task(OffsetDateTime due, boolean done, OffsetDateTime doneDate) {
        return new TargetElement(ID, 3, "Taxes", null, null, null, null, false, null, false, due,
                de.kirchrath.andy.target.dto.TargetPriority.HIGH, done, doneDate, List.of(), false, false);
    }

    @Test
    void thatACalendarAndATaskListShouldBeCheckedWithTheAccessToken() {
        // when / then
        assertThatCode(() -> client().check(TargetType.GOOGLE_CALENDAR, "tok")).doesNotThrowAnyException();
        assertThatCode(() -> client().check(TargetType.GOOGLE_TASKS, "tok")).doesNotThrowAnyException();
        assertThat(authorization).isEqualTo("Bearer tok");
        assertThat(requests).extracting(request -> request.split("\n")[0])
                .containsExactly("GET /calendar/v3/calendars/primary", "GET /tasks/v1/lists/@default");
        status.set(404);
        assertThatThrownBy(() -> client().check(TargetType.GOOGLE_CALENDAR, "tok")).isInstanceOf(TargetFailureException.class)
                .hasMessageContaining("404");
    }

    @Test
    void thatANewEventShouldBeCreatedWithAnIdFromTheElementAndAnUpdateShouldReplaceIt() {
        // when
        var created = client().saveEvent("tok", event(false, START.plusHours(1), "https://andy.test/a", "Main street", false), false);
        var updated = client().saveEvent("tok", event(false, null, null, null, true), true);

        // then
        assertThat(created).contains(HEX);
        assertThat(updated).contains(HEX);
        assertThat(requests.get(0)).startsWith("POST /calendar/v3/calendars/primary/events\n").contains("\"id\":\"" + HEX + "\"",
                "\"summary\":\"Dentist\"", "\"description\":\"Bring the card\\n\\nhttps://andy.test/a\"",
                "\"location\":\"Main street\"", "\"status\":\"confirmed\"", "\"source\":{\"title\":\"Andy\",\"url\":\"https://andy.test/a\"}",
                "\"start\":{\"dateTime\":\"2026-12-24T10:30:00+01:00\"}", "\"end\":{\"dateTime\":\"2026-12-24T11:30:00+01:00\"}");
        assertThat(requests.get(1)).startsWith("PUT /calendar/v3/calendars/primary/events/" + HEX + "\n")
                .contains("\"status\":\"cancelled\"", "\"end\":{\"dateTime\":\"2026-12-24T10:30:00+01:00\"}")
                .doesNotContain("location", "source");
    }

    @Test
    void thatAnAllDayEventShouldTakeTheDaysAndEndOnTheDayAfterTheLastOne() {
        // when
        client().saveEvent("tok", event(true, START.plusDays(1), null, null, false), false);
        client().saveEvent("tok", event(true, null, null, null, false), false);

        // then
        assertThat(requests.get(0)).contains("\"start\":{\"date\":\"2026-12-24\"}", "\"end\":{\"date\":\"2026-12-26\"}");
        assertThat(requests.get(1)).contains("\"start\":{\"date\":\"2026-12-24\"}", "\"end\":{\"date\":\"2026-12-25\"}");
    }

    @Test
    void thatAnEventThatExistsAlreadyShouldBeReplacedAndOneDeletedInTheCalendarShouldBeGone() {
        // given the event is known already (conflict), the second try replaces it
        statuses.addAll(List.of(409, 200));

        // when / then
        assertThat(client().saveEvent("tok", event(false, null, null, null, false), false)).contains(HEX);
        assertThat(requests).extracting(request -> request.split("\n")[0]).containsExactly(
                "POST /calendar/v3/calendars/primary/events", "PUT /calendar/v3/calendars/primary/events/" + HEX);

        // and when it was deleted
        status.set(404);
        assertThat(client().saveEvent("tok", event(false, null, null, null, false), true)).isEmpty();
        status.set(410);
        assertThat(client().saveEvent("tok", event(false, null, null, null, false), true)).isEmpty();
    }

    @Test
    void thatARefusedSignInAndOtherFailuresShouldBeFailuresOfTheTarget() {
        // when / then
        status.set(401);
        assertThatThrownBy(() -> client().saveEvent("tok", event(false, null, null, null, false), false))
                .isInstanceOfSatisfying(TargetFailureException.class, e -> assertThat(e.isAuthentication()).isTrue());
        status.set(403);
        assertThatThrownBy(() -> client().saveTask("tok", "@default", task(null, false, null), null))
                .isInstanceOfSatisfying(TargetFailureException.class, e -> assertThat(e.isAuthentication()).isFalse());
        status.set(500);
        assertThatThrownBy(() -> client().saveTask("tok", "@default", task(null, false, null), "t1")).hasMessageContaining("500");
    }

    @Test
    void thatANewTaskShouldGetTheIdOfGoogleAndAnUpdateShouldKeepIt() {
        // given
        answer.set("{\"id\": \"t1\"}");

        // when
        var created = client().saveTask("tok", "@default", task(START, false, null), null);
        var updated = client().saveTask("tok", "@default", task(null, true, START), "t1");

        // then
        assertThat(created).contains("t1");
        assertThat(updated).contains("t1");
        assertThat(requests.get(0)).startsWith("POST /tasks/v1/lists/@default/tasks\n").contains("\"title\":\"Taxes\"",
                "\"notes\":\"\"", "\"status\":\"needsAction\"", "\"completed\":null", "\"due\":\"2026-12-24T00:00:00.000Z\"");
        assertThat(requests.get(1)).startsWith("PATCH /tasks/v1/lists/@default/tasks/t1\n").contains("\"status\":\"completed\"",
                "\"completed\":\"2026-12-24T09:30:00Z\"", "\"due\":null");
        assertThat(client().saveTask("tok", "@default", task(null, true, null), "t1")).contains("t1");
        assertThat(requests.get(2)).contains("\"completed\":null");
    }

    @Test
    void thatATaskWithoutAnIdInTheAnswerShouldBeAFailureAndOneDeletedInTheListShouldBeGone() {
        // when / then
        answer.set("not json");
        assertThatThrownBy(() -> client().saveTask("tok", "@default", task(null, false, null), null)).hasMessageContaining("id");
        answer.set("");
        assertThatThrownBy(() -> client().saveTask("tok", "@default", task(null, false, null), null)).hasMessageContaining("id");
        status.set(404);
        assertThat(client().saveTask("tok", "@default", task(null, false, null), "t1")).isEmpty();
        assertThat(client().saveTask("tok", "@default", task(null, false, null), null)).isEmpty();
    }

    @Test
    void thatTheShoppingListShouldBeFoundByItsTitleOnAnyPageAndMadeIfMissing() {
        // given
        answers("{\"items\": [{\"id\": \"x\", \"title\": \"Other\"}], \"nextPageToken\": \"p2\"}",
                "{\"items\": [{\"id\": \"shop\", \"title\": \"Einkauf\"}]}");

        // when / then
        assertThat(client().shoppingList("tok")).isEqualTo("shop");
        assertThat(requests).containsExactly("GET /tasks/v1/users/@me/lists", "GET /tasks/v1/users/@me/lists?pageToken=p2");

        // and a list without id does not count, none at all makes a new one
        requests.clear();
        answers("{\"items\": [{\"title\": \"Einkauf\"}]}", "{\"id\": \"new\"}");
        assertThat(client().shoppingList("tok")).isEqualTo("new");
        assertThat(requests).containsExactly("GET /tasks/v1/users/@me/lists", "POST /tasks/v1/users/@me/lists");
    }

    private void answers(String... bodies) {
        var queue = new ArrayList<>(List.of(bodies));
        server.removeContext("/");
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            var bytes = queue.remove(0).getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
    }

    @Test
    void thatAFailureWhileFindingOrMakingTheShoppingListShouldBeAFailureOfTheTarget() {
        // when / then
        status.set(500);
        assertThatThrownBy(() -> client().shoppingList("tok")).hasMessageContaining("500");
        statuses.addAll(List.of(200, 403));
        assertThatThrownBy(() -> client().shoppingList("tok")).hasMessageContaining("403");
        statuses.addAll(List.of(200, 200));
        answer.set("{}");
        assertThatThrownBy(() -> client().shoppingList("tok")).hasMessageContaining("id of the list");
    }

    @Test
    void thatATaskShouldBeDeletedInItsListAndOneThatIsGoneAlreadyShouldDoNoHarm() {
        // when / then
        client().deleteTask("tok", "shop", "t1");
        assertThat(requests.get(0)).startsWith("DELETE /tasks/v1/lists/shop/tasks/t1\n");
        status.set(404);
        client().deleteTask("tok", "shop", "t1");
        status.set(410);
        client().deleteTask("tok", "shop", "t1");
        status.set(500);
        assertThatThrownBy(() -> client().deleteTask("tok", "shop", "t1")).hasMessageContaining("500");
    }

    @Test
    void thatAServerThatCannotBeReachedShouldBeAFailureOfTheTarget() {
        // given
        var client = client();
        server.stop(0);

        // when / then
        assertThatThrownBy(() -> client.saveTask("tok", "@default", task(null, false, null), null)).isInstanceOf(TargetFailureException.class)
                .hasMessageContaining("failed");
    }

    @Test
    void thatAnInterruptedTransferShouldBeAFailureAndKeepTheInterruption() {
        // given
        var client = client();
        Thread.currentThread().interrupt();

        // when / then
        try {
            assertThatThrownBy(() -> client.saveTask("tok", "@default", task(null, false, null), null))
                    .isInstanceOf(TargetFailureException.class).hasMessageContaining("interrupted");
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void thatTheDefaultAddressShouldBeUsedWithoutAConfiguredOne() {
        // when / then the request cannot go to the real server in a test, so only the way to find the address is checked
        assertThat(GoogleTargetClient.base(new OAuthProperties(null, null, null, null))).isEqualTo("https://www.googleapis.com");
        assertThat(GoogleTargetClient.base(new OAuthProperties(null, null, null, Map.of()))).isEqualTo("https://www.googleapis.com");
        assertThat(GoogleTargetClient.base(new OAuthProperties(null, null, null,
                Map.of("google", new OAuthProperties.Provider("i", "s", null, null, null, null))))).isEqualTo("https://www.googleapis.com");
        assertThat(GoogleTargetClient.base(new OAuthProperties(null, null, null,
                Map.of("google", new OAuthProperties.Provider("i", "s", null, null, "http://x", null))))).isEqualTo("http://x");
    }
}
