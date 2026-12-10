package de.kirchrath.andy.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.notification.data.entity.Notification;
import de.kirchrath.andy.notification.data.repository.NotificationRepository;
import de.kirchrath.andy.platform.api.ElementKind;
import de.kirchrath.andy.platform.api.ElementTypes;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.source.api.SourceAppointmentEventDto;
import de.kirchrath.andy.source.api.SourceTaskEventDto;
import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.data.entity.SourceCursor;
import de.kirchrath.andy.source.data.entity.SourceElement;
import de.kirchrath.andy.source.data.entity.SourceType;
import de.kirchrath.andy.source.data.repository.SourceCursorRepository;
import de.kirchrath.andy.source.data.repository.SourceElementRepository;
import de.kirchrath.andy.source.data.repository.SourceRepository;
import de.kirchrath.andy.source.services.SourcePollApplicationService;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** A calendar server (JDK HTTP server): the first read, later changes, deletions and the failures of a CalDAV source. */
@SpringBootTest
@Import(TestcontainersConfig.class)
class SourceCalendarIntegrationTest {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Pattern TOKEN = Pattern.compile("<d:sync-token>(.*?)</d:sync-token>");
    private static final Pattern HREF = Pattern.compile("<d:href>(.*?)</d:href>");

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantEncryption encryption;

    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private SourceCursorRepository cursorRepository;

    @Autowired
    private SourceElementRepository elementRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private SourcePollApplicationService pollService;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private Push push;

    @MockitoBean
    private ElementTypes elementTypes;

    private HttpServer server;
    private final java.util.List<String> requestedTokens = new java.util.ArrayList<>();
    private final Map<String, String> entries = new TreeMap<>();
    private final Map<String, Integer> changedAt = new TreeMap<>();
    private final Map<String, Integer> removedAt = new TreeMap<>();
    private int version;
    private String password = "secret";
    private String rateLimit;
    private UUID tenantId;
    private final String owner = UUID.randomUUID().toString();

    @BeforeEach
    void setUp() throws IOException {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        when(elementTypes.isEnabled(any())).thenReturn(true);
        clearInvocations(eventPublisher, push);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            var expected = "Basic " + java.util.Base64.getEncoder().encodeToString(("me:" + password).getBytes(StandardCharsets.UTF_8));
            var answer = rateLimit != null ? new String[] {"429", ""} : !expected.equals(exchange.getRequestHeaders().getFirst("Authorization")) ? new String[] {"401", ""}
                    : body.contains("sync-collection") ? sync(body) : body.contains("multiget") ? multiget(body)
                    : new String[] {"207", multistatus("")};
            var bytes = answer[1].getBytes(StandardCharsets.UTF_8);
            if (rateLimit != null && !rateLimit.isEmpty()) {
                exchange.getResponseHeaders().add("Retry-After", rateLimit);
            }
            exchange.sendResponseHeaders(Integer.parseInt(answer[0]), bytes.length == 0 ? -1 : bytes.length);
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

    @Test
    void thatACalendarShouldResultIntoAppointmentsAndTasksAndLaterChangesAndDeletions() {
        // given
        put("/cal/a.ics", event("a", "Dentist", 10));
        put("/cal/b.ics", series("b", 3));
        put("/cal/c.ics", todo("c", "Taxes", false));
        var source = source();

        // when
        poll();

        // then
        assertThat(appointments()).hasSize(4).allSatisfy(event -> {
            assertThat(event.revision()).isEqualTo(1);
            assertThat(event.deleted()).isFalse();
            assertThat(event.sourceId()).isEqualTo(source.id());
        });
        assertThat(appointments()).extracting(SourceAppointmentEventDto::title).containsExactlyInAnyOrder("Dentist",
                "Series", "Series", "Series");
        assertThat(appointments().stream().map(SourceAppointmentEventDto::id).distinct()).hasSize(4);
        assertThat(tasks()).singleElement().satisfies(task -> {
            assertThat(task.title()).isEqualTo("Taxes");
            assertThat(task.completed()).isFalse();
        });
        assertThat(cursor(source).syncToken()).isEqualTo("3");
        assertThat(elements(source)).hasSize(5);

        // when nothing changed
        clearInvocations(eventPublisher);
        poll();

        // then
        assertThat(appointments()).isEmpty();
        assertThat(tasks()).isEmpty();

        // when the entries change: a title, a shorter series, a removed task
        put("/cal/a.ics", event("a", "Dentist changed", 10));
        put("/cal/b.ics", series("b", 2));
        remove("/cal/c.ics");
        poll();

        // then
        assertThat(appointments().stream().filter(event -> !event.deleted()))
                .extracting(SourceAppointmentEventDto::title, SourceAppointmentEventDto::revision)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Dentist changed", 2L));
        assertThat(appointments().stream().filter(SourceAppointmentEventDto::deleted)).singleElement()
                .satisfies(event -> assertThat(event.revision()).isEqualTo(2));
        assertThat(tasks()).singleElement().satisfies(task -> {
            assertThat(task.deleted()).isTrue();
            assertThat(task.revision()).isEqualTo(2);
        });
        assertThat(elements(source).stream().filter(SourceElement::deleted)).hasSize(2);

        // when the series is longer again, the entry comes back
        clearInvocations(eventPublisher);
        put("/cal/b.ics", series("b", 3));
        poll();

        // then
        assertThat(appointments().stream().filter(event -> !event.deleted())).singleElement()
                .satisfies(event -> assertThat(event.revision()).isEqualTo(3));
    }

    @Test
    void thatACalendarShouldBeReadAsAWholeAgainAfterTheInterval() {
        // given
        put("/cal/a.ics", event("a", "Dentist", 10));
        var source = source();
        poll();
        assertThat(requestedTokens).containsExactly("");
        var firstFullRead = cursor(source).fullReadAt();
        assertThat(firstFullRead).isNotNull();

        // when the next read is within the interval
        clearInvocations(eventPublisher);
        poll();

        // then it asks for the changes since the token
        assertThat(requestedTokens).containsExactly("", "1");
        assertThat(cursor(source).fullReadAt()).isEqualTo(firstFullRead);

        // when the last whole read is longer ago than the interval
        context.runInTenant(tenantId, () -> cursorRepository.save(
                cursor(source).toBuilder().fullReadAt(firstFullRead.minusDays(2)).build()));
        poll();

        // then everything is read again, what did not change is not sent again
        assertThat(requestedTokens).containsExactly("", "1", "");
        assertThat(appointments()).isEmpty();
        assertThat(cursor(source).fullReadAt()).isAfter(firstFullRead.minusDays(1));

        // when a calendar read before has no time of a whole read yet
        context.runInTenant(tenantId, () -> cursorRepository.save(cursor(source).toBuilder().fullReadAt(null).build()));
        poll();

        // then it is read as a whole as well
        assertThat(requestedTokens).containsExactly("", "1", "", "");
        assertThat(cursor(source).fullReadAt()).isNotNull();
    }

    @Test
    void thatATokenTheServerDoesNotKnowShouldResultIntoReadingEverythingAgain() {
        // given
        put("/cal/a.ics", event("a", "Dentist", 10));
        var source = source();
        poll();
        clearInvocations(eventPublisher);
        context.runInTenant(tenantId, () -> cursorRepository.save(cursor(source).toBuilder().syncToken("bad").build()));

        // when
        poll();

        // then
        assertThat(appointments()).isEmpty();
        assertThat(cursor(source).syncToken()).isEqualTo("1");
    }

    @Test
    void thatDisabledElementTypesShouldNotBeRead() {
        // given
        when(elementTypes.isEnabled(ElementKind.TASK)).thenReturn(false);
        put("/cal/a.ics", event("a", "Dentist", 10));
        put("/cal/c.ics", todo("c", "Taxes", true));
        var source = source();

        // when
        poll();

        // then
        assertThat(appointments()).hasSize(1);
        assertThat(tasks()).isEmpty();
        assertThat(elements(source)).hasSize(1);
    }

    @Test
    void thatABrokenEntryShouldBeSkippedAndTheCursorShouldMove() {
        // given
        put("/cal/a.ics", "garbage");
        put("/cal/b.ics", event("b", "Dentist", 10));
        var source = source();

        // when
        poll();

        // then
        assertThat(appointments()).extracting(SourceAppointmentEventDto::title).containsExactly("Dentist");
        assertThat(cursor(source).syncToken()).isEqualTo("2");
    }

    @Test
    void thatARefusedSignInShouldNotifyAtOnceAndANextSuccessfulReadShouldTakeTheNotificationBack() {
        // given
        put("/cal/a.ics", event("a", "Dentist", 10));
        var source = source();
        password = "changed";

        // when
        poll();

        // then
        assertThat(cursor(source)).extracting(SourceCursor::syncToken, SourceCursor::failures).containsExactly(null, 1);
        assertThat(notifications()).hasSize(1);
        assertThat(appointments()).isEmpty();

        // when
        password = "secret";
        pollDue();

        // then
        assertThat(cursor(source).failures()).isZero();
        assertThat(notifications()).isEmpty();
        assertThat(appointments()).hasSize(1);
    }

    @Test
    void thatARateLimitShouldMakeTheSourceWaitWithoutCountingAsFailure() {
        // given
        put("/cal/a.ics", event("a", "Dentist", 10));
        var source = source();

        // when / then: no Retry-After, a short one, a long one and an unusable one
        for (var header : List.of("", "300", "99999", "soon")) {
            rateLimit = header;
            pollDue();
            var wait = java.time.Duration.between(java.time.OffsetDateTime.now(), cursor(source).nextAttempt()).toSeconds();
            assertThat(wait).isBetween(header.equals("300") ? 290L : header.equals("99999") ? 3590L : 50L,
                    header.equals("300") ? 310L : header.equals("99999") ? 3610L : 70L);
            assertThat(cursor(source).failures()).isZero();
        }
        assertThat(notifications()).isEmpty();
        assertThat(appointments()).isEmpty();

        // when the limit is gone
        rateLimit = null;
        pollDue();

        // then
        assertThat(appointments()).hasSize(1);
        assertThat(cursor(source).nextAttempt()).isNull();
    }

    private String[] sync(String body) {
        var matcher = TOKEN.matcher(body);
        var token = matcher.find() ? matcher.group(1) : "";
        requestedTokens.add(token);
        if (token.equals("bad")) {
            return new String[] {"403", "<d:error xmlns:d=\"DAV:\"><d:valid-sync-token/></d:error>"};
        }
        var since = token.isEmpty() ? 0 : Integer.parseInt(token);
        var responses = new StringBuilder("<d:response><d:href>/cal/</d:href></d:response>");
        changedAt.forEach((href, at) -> {
            if (at > since && entries.containsKey(href)) {
                responses.append("<d:response><d:href>").append(href).append("</d:href></d:response>");
            }
        });
        if (since > 0) {
            removedAt.forEach((href, at) -> {
                if (at > since) {
                    responses.append("<d:response><d:href>").append(href)
                            .append("</d:href><d:status>HTTP/1.1 404 Not Found</d:status></d:response>");
                }
            });
        }
        return new String[] {"207", multistatus(responses + "<d:sync-token>" + version + "</d:sync-token>")};
    }

    private String[] multiget(String body) {
        var responses = new StringBuilder();
        var matcher = HREF.matcher(body);
        while (matcher.find()) {
            var data = entries.get(matcher.group(1));
            responses.append("<d:response><d:href>").append(matcher.group(1)).append("</d:href><d:propstat><d:prop>")
                    .append("<c:calendar-data>").append(data.replace("&", "&amp;")).append("</c:calendar-data>")
                    .append("</d:prop></d:propstat></d:response>");
        }
        return new String[] {"207", multistatus(responses.toString())};
    }

    private static String multistatus(String content) {
        return "<d:multistatus xmlns:d=\"DAV:\" xmlns:c=\"urn:ietf:params:xml:ns:caldav\">" + content + "</d:multistatus>";
    }

    private void put(String href, String data) {
        entries.put(href, data);
        changedAt.put(href, ++version);
        removedAt.remove(href);
    }

    private void remove(String href) {
        entries.remove(href);
        removedAt.put(href, ++version);
    }

    private static String calendar(String component) {
        return "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//test//EN\r\n" + component + "\r\nEND:VCALENDAR\r\n";
    }

    private static String event(String uid, String title, int inDays) {
        return calendar("BEGIN:VEVENT\r\nUID:" + uid + "\r\nDTSTART:" + LocalDate.now().plusDays(inDays).format(DAY)
                + "T100000Z\r\nDTEND:" + LocalDate.now().plusDays(inDays).format(DAY) + "T110000Z\r\nSUMMARY:" + title
                + "\r\nEND:VEVENT");
    }

    private static String series(String uid, int count) {
        return calendar("BEGIN:VEVENT\r\nUID:" + uid + "\r\nDTSTART:" + LocalDate.now().plusDays(2).format(DAY)
                + "T100000Z\r\nRRULE:FREQ=WEEKLY;COUNT=" + count + "\r\nSUMMARY:Series\r\nEND:VEVENT");
    }

    private static String todo(String uid, String title, boolean completed) {
        return calendar("BEGIN:VTODO\r\nUID:" + uid + "\r\nSUMMARY:" + title + "\r\nPRIORITY:1\r\n"
                + (completed ? "STATUS:COMPLETED\r\n" : "") + "END:VTODO");
    }

    private Source source() {
        return context.callInTenant(tenantId, () -> sourceRepository.save(Source.builder()
                .owner(owner)
                .type(SourceType.CALENDAR_CALDAV)
                .name("Calendar")
                .url(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/cal/").toString())
                .username("me")
                .password(encryption.encrypt("secret"))
                .since(LocalDate.now().minusDays(1))
                .build()));
    }

    private void pollDue() {
        context.runInTenant(tenantId, () -> cursorRepository.findAll()
                .forEach(cursor -> cursorRepository.save(cursor.toBuilder().nextAttempt(null).build())));
        poll();
    }

    private void poll() {
        context.runInTenant(tenantId, pollService::poll);
    }

    private SourceCursor cursor(Source source) {
        return context.callInTenant(tenantId, () -> cursorRepository.findBySourceId(source.id())).orElseThrow();
    }

    private List<SourceElement> elements(Source source) {
        return context.callInTenant(tenantId, () -> new ArrayList<>(elementRepository.findAll())).stream()
                .filter(element -> element.sourceId().equals(source.id())).toList();
    }

    private List<Notification> notifications() {
        return context.callInTenant(tenantId, () -> notificationRepository.findAll());
    }

    private List<SourceAppointmentEventDto> appointments() {
        var captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, atLeast(0)).publish(eq("andy_source_appointment"), any(), captor.capture());
        return captor.getAllValues().stream().map(SourceAppointmentEventDto.class::cast).toList();
    }

    private List<SourceTaskEventDto> tasks() {
        var captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, atLeast(0)).publish(eq("andy_source_task"), any(), captor.capture());
        return captor.getAllValues().stream().map(SourceTaskEventDto.class::cast).toList();
    }
}
