package de.kirchrath.andy.source.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.source.api.SourceTaskPriorityDto;
import de.kirchrath.andy.platform.api.OAuthProperties;
import de.kirchrath.andy.source.config.SourceProperties;
import de.kirchrath.andy.source.data.entity.SourceType;
import de.kirchrath.andy.source.exception.SourceFetchException;

class CalendarApisTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    private static final LocalDate SINCE = LocalDate.of(2026, 1, 1);
    private static final ZonedDateTime UNTIL = ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, ZONE);

    private HttpServer server;
    private String base;
    private final List<String> requests = new ArrayList<>();
    private final List<String> authorizations = new ArrayList<>();
    private int status = 200;
    private String retryAfter;
    private Map<String, String> answers = Map.of();
    private CalendarApis apis;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            var path = exchange.getRequestURI().getRawPath() + (exchange.getRequestURI().getRawQuery() == null ? ""
                    : "?" + exchange.getRequestURI().getRawQuery());
            requests.add(path);
            authorizations.add(exchange.getRequestHeaders().getFirst("Authorization"));
            if (retryAfter != null) {
                exchange.getResponseHeaders().add("Retry-After", retryAfter);
            }
            var body = answers.entrySet().stream().filter(entry -> path.contains(entry.getKey())).findFirst()
                    .map(Map.Entry::getValue).orElse("{}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        var properties = new SourceProperties(true, 5, 50, 1000, Duration.ofSeconds(5), Duration.ofMinutes(1),
                Duration.ofHours(1), Duration.ofDays(1), Map.of());
        var oauth = new OAuthProperties("https://x/cb", "s", Duration.ofMinutes(10), Map.of(
                "google", new OAuthProperties.Provider(null, null, base, null),
                "microsoft", new OAuthProperties.Provider(null, null, base, null)));
        var api = new JsonApi(properties);
        apis = new CalendarApis(new GoogleCalendarClient(api), new MicrosoftCalendarClient(api), oauth);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void thatGoogleEventsAndTasksShouldBeReadAcrossPages() {
        // given
        answers = new java.util.LinkedHashMap<>();
        var map = (Map<String, String>) answers;
        map.put("events?singleEvents=true&maxResults=250&timeMin=2026-01-01T00%3A00%2B01%3A00&timeMax=2027-01-01T00%3A00%2B01%3A00&pageToken=p2",
                "{\"items\": [{\"id\": \"e4\", \"summary\": \"Second page\", \"location\": \"Here\", \"description\": \"Text\","
                        + "\"start\": {\"dateTime\": \"2026-03-10T10:00:00+01:00\"}, \"end\": {\"dateTime\": \"2026-03-10T11:00:00+01:00\"}}]}");
        map.put("/events?", "{\"nextPageToken\": \"p2\", \"items\": ["
                + "{\"id\": \"e1\", \"status\": \"confirmed\", \"summary\": \" Dentist \", \"start\": {\"dateTime\": \"2026-03-10T09:00:00Z\"},"
                + " \"end\": {\"dateTime\": \"2026-03-10T10:00:00Z\"}},"
                + "{\"id\": \"e2\", \"start\": {\"date\": \"2026-03-11\"}, \"end\": {\"date\": \"2026-03-12\"}},"
                + "{\"id\": \"e3\", \"summary\": \"Trip\", \"start\": {\"date\": \"2026-03-11\"}, \"end\": {\"date\": \"2026-03-14\"}},"
                + "{\"id\": \"gone\", \"status\": \"cancelled\"}]}");
        map.put("tasks?showCompleted=true&showHidden=true&maxResults=100&pageToken=t2", "{\"items\": [{\"id\": \"t4\", \"title\": \"Late\", \"status\": \"needsAction\"}]}");
        map.put("/tasks?", "{\"nextPageToken\": \"t2\", \"items\": ["
                + "{\"id\": \"t1\", \"title\": \"Taxes\", \"notes\": \"Soon\", \"status\": \"needsAction\", \"due\": \"2026-03-20T00:00:00.000Z\"},"
                + "{\"id\": \"t2\", \"title\": \"Done\", \"status\": \"completed\", \"completed\": \"2026-02-01T10:00:00.000Z\"},"
                + "{\"id\": \"t3\", \"status\": \"completed\", \"completed\": \"2025-02-01T10:00:00.000Z\"},"
                + "{\"id\": \"t5\", \"title\": \"No time\", \"status\": \"completed\"}]}");

        // when
        var content = apis.read(SourceType.CALENDAR_GOOGLE, "tok", SINCE, UNTIL, ZONE);

        // then
        assertThat(content.events()).extracting(CalendarEntry::key).containsExactly("e1", "e2", "e3", "e4");
        var events = content.events().stream().map(CalendarEntry.Event.class::cast).toList();
        assertThat(events.get(0)).satisfies(event -> {
            assertThat(event.title()).isEqualTo("Dentist");
            assertThat(event.start()).hasToString("2026-03-10T10:00+01:00");
            assertThat(event.end()).hasToString("2026-03-10T11:00+01:00");
            assertThat(event.allDay()).isFalse();
        });
        assertThat(events.get(1)).satisfies(event -> {
            assertThat(event.title()).isEqualTo("(untitled)");
            assertThat(event.allDay()).isTrue();
            assertThat(event.end()).isNull();
        });
        assertThat(events.get(2).end()).hasToString("2026-03-13T00:00+01:00");
        assertThat(events.get(3)).extracting(CalendarEntry.Event::location, CalendarEntry.Event::description)
                .containsExactly("Here", "Text");
        assertThat(content.tasks()).extracting(CalendarEntry::key).containsExactly("t1", "t2", "t5", "t4");
        var tasks = content.tasks().stream().map(CalendarEntry.Todo.class::cast).toList();
        assertThat(tasks.get(0)).satisfies(task -> {
            assertThat(task.title()).isEqualTo("Taxes");
            assertThat(task.description()).isEqualTo("Soon");
            assertThat(task.dueDate()).hasToString("2026-03-20T00:00+01:00");
            assertThat(task.completed()).isFalse();
            assertThat(task.priority()).isEqualTo(SourceTaskPriorityDto.NORMAL);
        });
        assertThat(tasks.get(1).completed()).isTrue();
        assertThat(authorizations).containsOnly("Bearer tok");
    }

    @Test
    void thatMicrosoftEventsAndTasksShouldBeReadAcrossPages() {
        // given
        var map = new java.util.LinkedHashMap<String, String>();
        map.put("calendarView?page=2", "{\"value\": [{\"id\": \"m3\", \"subject\": \"Second page\", \"start\": {\"dateTime\": \"2026-03-12T08:00:00.0000000\"},"
                + " \"end\": {\"dateTime\": \"2026-03-12T09:00:00.0000000\"}, \"isAllDay\": false,"
                + " \"location\": {\"displayName\": \"Room\"}, \"body\": {\"content\": \"Agenda\"}}]}");
        map.put("/calendarView?", "{\"@odata.nextLink\": \"" + base + "/v1.0/me/calendarView?page=2\", \"value\": ["
                + "{\"id\": \"m1\", \"subject\": \"Dentist\", \"start\": {\"dateTime\": \"2026-03-10T09:00:00.0000000\"},"
                + " \"end\": {\"dateTime\": \"2026-03-10T10:00:00.0000000\"}, \"isAllDay\": false},"
                + "{\"id\": \"m2\", \"start\": {\"dateTime\": \"2026-03-11T00:00:00.0000000\"}, \"end\": {\"dateTime\": \"2026-03-14T00:00:00.0000000\"},"
                + " \"isAllDay\": true},"
                + "{\"id\": \"gone\", \"isCancelled\": true}]}");
        map.put("/todo/lists/L1/tasks?page=2", "{\"value\": [{\"id\": \"k4\", \"title\": \"Late\", \"status\": \"notStarted\"}]}");
        map.put("/todo/lists/L1/tasks", "{\"@odata.nextLink\": \"" + base + "/v1.0/me/todo/lists/L1/tasks?page=2\", \"value\": ["
                + "{\"id\": \"k1\", \"title\": \"Taxes\", \"importance\": \"high\", \"status\": \"notStarted\","
                + " \"body\": {\"content\": \"Soon\"}, \"dueDateTime\": {\"dateTime\": \"2026-03-20T00:00:00.0000000\", \"timeZone\": \"UTC\"}},"
                + "{\"id\": \"k2\", \"title\": \"Low\", \"importance\": \"low\", \"status\": \"completed\","
                + " \"completedDateTime\": {\"dateTime\": \"2026-02-01T10:00:00.0000000\"}},"
                + "{\"id\": \"k3\", \"importance\": \"normal\", \"status\": \"completed\","
                + " \"completedDateTime\": {\"dateTime\": \"2025-02-01T10:00:00.0000000\"}},"
                + "{\"id\": \"k5\", \"title\": \"No time\", \"status\": \"completed\"}]}");
        map.put("/todo/lists", "{\"value\": [{\"id\": \"L0\", \"wellknownListName\": \"none\"},"
                + " {\"id\": \"L1\", \"wellknownListName\": \"defaultList\"}]}");
        answers = map;

        // when
        var content = apis.read(SourceType.CALENDAR_MICROSOFT, "tok", SINCE, UNTIL, ZONE);

        // then
        assertThat(content.events()).extracting(CalendarEntry::key).containsExactly("m1", "m2", "m3");
        var events = content.events().stream().map(CalendarEntry.Event.class::cast).toList();
        assertThat(events.get(0).start()).hasToString("2026-03-10T10:00+01:00");
        assertThat(events.get(0).title()).isEqualTo("Dentist");
        assertThat(events.get(1)).satisfies(event -> {
            assertThat(event.title()).isEqualTo("(untitled)");
            assertThat(event.allDay()).isTrue();
            assertThat(event.end()).hasToString("2026-03-13T00:00+01:00");
        });
        assertThat(events.get(2)).extracting(CalendarEntry.Event::location, CalendarEntry.Event::description)
                .containsExactly("Room", "Agenda");
        assertThat(content.tasks()).extracting(CalendarEntry::key).containsExactly("k1", "k2", "k5", "k4");
        var tasks = content.tasks().stream().map(CalendarEntry.Todo.class::cast).toList();
        assertThat(tasks).extracting(CalendarEntry.Todo::priority).containsExactly(SourceTaskPriorityDto.HIGH,
                SourceTaskPriorityDto.LOW, SourceTaskPriorityDto.NORMAL, SourceTaskPriorityDto.NORMAL);
        assertThat(tasks.get(0).dueDate()).hasToString("2026-03-20T01:00+01:00");
        assertThat(tasks.get(0).description()).isEqualTo("Soon");
    }

    @Test
    void thatAMicrosoftAccountWithoutADefaultListShouldHaveNoTasks() {
        // given
        answers = Map.of("/todo/lists", "{\"value\": [{\"id\": \"L0\", \"wellknownListName\": \"none\"}]}");

        // when
        var content = apis.read(SourceType.CALENDAR_MICROSOFT, "tok", SINCE, UNTIL, ZONE);

        // then
        assertThat(content.tasks()).isEmpty();
        assertThat(content.events()).isEmpty();
    }

    @Test
    void thatTheAddressOfTheApiShouldDefaultToTheOneOfTheProvider() {
        // when / then
        assertThat(CalendarApis.base(new OAuthProperties("r", "s", null, null), "google", "https://g"))
                .isEqualTo("https://g");
        assertThat(CalendarApis.base(new OAuthProperties("r", "s", null, Map.of()), "google", "https://g"))
                .isEqualTo("https://g");
        assertThat(CalendarApis.base(new OAuthProperties("r", "s", null,
                Map.of("google", new OAuthProperties.Provider(null, null, null, null))), "google", "https://g"))
                .isEqualTo("https://g");
        assertThat(CalendarApis.base(new OAuthProperties("r", "s", null,
                Map.of("google", new OAuthProperties.Provider(null, null, "http://t", null))), "google", "https://g"))
                .isEqualTo("http://t");
    }

    @Test
    void thatARateLimitShouldTellHowLongToWait() {
        // given
        status = 429;
        retryAfter = "120";

        // when / then
        assertThatThrownBy(() -> apis.read(SourceType.CALENDAR_GOOGLE, "tok", SINCE, UNTIL, ZONE))
                .isInstanceOfSatisfying(SourceFetchException.class,
                        e -> assertThat(e.retryAfter()).isEqualTo(Duration.ofSeconds(120)));
        retryAfter = "soon";
        assertThatThrownBy(() -> apis.read(SourceType.CALENDAR_GOOGLE, "tok", SINCE, UNTIL, ZONE))
                .isInstanceOfSatisfying(SourceFetchException.class, e -> assertThat(e.retryAfter()).isEqualTo(Duration.ZERO));
        retryAfter = null;
        assertThatThrownBy(() -> apis.read(SourceType.CALENDAR_GOOGLE, "tok", SINCE, UNTIL, ZONE))
                .isInstanceOfSatisfying(SourceFetchException.class, e -> assertThat(e.retryAfter()).isEqualTo(Duration.ZERO));
    }

    @Test
    void thatRefusedAccessShouldBeAnAuthenticationFailureAndOtherErrorsNot() {
        // when / then
        for (var refused : List.of(401, 403)) {
            status = refused;
            assertThatThrownBy(() -> apis.read(SourceType.CALENDAR_GOOGLE, "tok", SINCE, UNTIL, ZONE))
                    .isInstanceOfSatisfying(SourceFetchException.class, e -> assertThat(e.isAuthentication()).isTrue());
        }
        status = 500;
        assertThatThrownBy(() -> apis.read(SourceType.CALENDAR_GOOGLE, "tok", SINCE, UNTIL, ZONE))
                .isInstanceOfSatisfying(SourceFetchException.class, e -> assertThat(e.isAuthentication()).isFalse());
    }

    @Test
    void thatTheReasonOfTheProviderShouldBePartOfTheMessage() {
        // given
        status = 403;
        var cases = Map.of(
                "{\"error\": {\"message\": \"Google Calendar API has not been used\"}}", ": Google Calendar API has not been used",
                "{\"error\": \"access_denied\"}", ": access_denied",
                "{\"error\": {\"code\": 403}}", "",
                "{}", "",
                "<html>", "");

        // when / then
        cases.forEach((body, detail) -> {
            answers = Map.of("/events?", body, "/calendars", body);
            assertThatThrownBy(() -> apis.read(SourceType.CALENDAR_GOOGLE, "tok", SINCE, UNTIL, ZONE))
                    .isInstanceOf(SourceFetchException.class).hasMessageEndingWith("status 403" + detail);
        });
    }

    @Test
    void thatALongReasonShouldBeCutOff() {
        // given
        status = 403;
        answers = Map.of("/events?", "{\"error\": \"" + "x".repeat(500) + "\"}", "/calendars", "{\"error\": \"" + "x".repeat(500) + "\"}");

        // when / then
        assertThatThrownBy(() -> apis.read(SourceType.CALENDAR_GOOGLE, "tok", SINCE, UNTIL, ZONE))
                .isInstanceOf(SourceFetchException.class).hasMessageEndingWith(": " + "x".repeat(300));
    }

    @Test
    void thatAnAnswerThatIsNotJsonOrTooLargeOrUnreachableShouldResultIntoAFailure() {
        // given
        answers = Map.of("/events?", "not json");

        // when / then
        assertThatThrownBy(() -> apis.read(SourceType.CALENDAR_GOOGLE, "tok", SINCE, UNTIL, ZONE))
                .isInstanceOf(SourceFetchException.class);
        answers = Map.of("/events?", "x".repeat(10 * 1024 * 1024 + 1));
        assertThatThrownBy(() -> apis.read(SourceType.CALENDAR_GOOGLE, "tok", SINCE, UNTIL, ZONE))
                .isInstanceOf(SourceFetchException.class).hasMessageContaining("too large");
        server.stop(0);
        assertThatThrownBy(() -> apis.read(SourceType.CALENDAR_GOOGLE, "tok", SINCE, UNTIL, ZONE))
                .isInstanceOf(SourceFetchException.class);
    }

    @Test
    void thatAnInterruptedReadShouldKeepTheInterruption() {
        // given
        Thread.currentThread().interrupt();

        // when / then
        try {
            assertThatThrownBy(() -> apis.read(SourceType.CALENDAR_GOOGLE, "tok", SINCE, UNTIL, ZONE))
                    .isInstanceOf(SourceFetchException.class).hasMessageContaining("interrupted");
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }
}
