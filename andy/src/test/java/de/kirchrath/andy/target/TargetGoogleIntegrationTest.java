package de.kirchrath.andy.target;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.oauthapp.data.entity.OAuthApplication;
import de.kirchrath.andy.oauthapp.data.repository.OAuthApplicationRepository;
import de.kirchrath.andy.platform.api.OAuthProvider;
import de.kirchrath.andy.appointment.api.AppointmentStatusDto;
import de.kirchrath.andy.notification.data.repository.NotificationRepository;
import de.kirchrath.andy.platform.api.NotificationKind;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.target.data.entity.Target;
import de.kirchrath.andy.target.data.entity.TargetSync;
import de.kirchrath.andy.target.data.entity.TargetSyncStatus;
import de.kirchrath.andy.target.data.repository.TargetRepository;
import de.kirchrath.andy.target.data.repository.TargetSyncRepository;
import de.kirchrath.andy.target.services.TargetSyncApplicationService;
import de.kirchrath.andy.task.api.TaskPriorityDto;
import de.kirchrath.andy.task.api.TaskStatusDto;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** Targets at Google: creating, consenting, testing and sending to a fake Google (JDK HTTP server). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class TargetGoogleIntegrationTest {

    private static final HttpServer GOOGLE = google();
    private static final List<String> REQUESTS = Collections.synchronizedList(new ArrayList<>());
    private static volatile int tokenStatus = 200;
    private static volatile int apiStatus = 200;
    private static volatile String tokenAnswer = "{\"refresh_token\": \"refresh-1\", \"access_token\": \"access-1\"}";

    private static HttpServer google() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/token", exchange -> answer(exchange, tokenStatus, tokenAnswer));
            server.createContext("/", exchange -> {
                var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                REQUESTS.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath() + " "
                        + exchange.getRequestHeaders().getFirst("Authorization") + "\n" + body);
                answer(exchange, apiStatus, "{\"id\": \"google-task-1\"}");
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void answer(HttpExchange exchange, int code, String body) throws IOException {
        exchange.getRequestBody().readAllBytes();
        var bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(code, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    @DynamicPropertySource
    static void google(DynamicPropertyRegistry registry) {
        registry.add("app.oauth.providers.google.token-url", () -> "http://127.0.0.1:" + GOOGLE.getAddress().getPort() + "/token");
        registry.add("app.oauth.providers.google.api-url", () -> "http://127.0.0.1:" + GOOGLE.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        GOOGLE.stop(0);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantEncryption encryption;

    @Autowired
    private OAuthApplicationRepository oauthApplicationRepository;

    @Autowired
    private TargetRepository targetRepository;

    @Autowired
    private TargetSyncRepository syncRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private TargetSyncApplicationService service;

    @MockitoBean
    private Push push;

    private UUID tenantId;
    private final String owner = UUID.randomUUID().toString();

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        context.runInTenant(tenantId, () -> oauthApplicationRepository.save(OAuthApplication.builder()
                .provider(OAuthProvider.GOOGLE).clientId("google-client").clientSecret(encryption.encrypt("google-secret")).build()));
        tokenStatus = 200;
        apiStatus = 200;
        tokenAnswer = "{\"refresh_token\": \"refresh-1\", \"access_token\": \"access-1\"}";
        REQUESTS.clear();
    }

    @Test
    void thatAGoogleTargetShouldNeedNoAddressAndConnectThroughTheConsent() throws Exception {
        // when
        var id = create("GOOGLE_CALENDAR", "APPOINTMENT");

        // then
        assertThat(stored(id)).extracting(Target::type, Target::url, Target::username, Target::password)
                .containsExactly(de.kirchrath.andy.target.data.entity.TargetType.GOOGLE_CALENDAR, null, null, null);
        mockMvc.perform(get("/t/{tenantId}/targets/{id}", tenantId, id).with(member()))
                .andExpect(content().string(not(containsString(":null"))))
                .andExpect(jsonPath("$.type").value("GOOGLE_CALENDAR"))
                .andExpect(jsonPath("$.passwordSet").value(false));

        // when the member connects it
        var url = URI.create(mockMvc.perform(post("/t/{tenantId}/targets/{id}/connect", tenantId, id).with(member()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value(startsWith("https://accounts.google.com/")))
                .andExpect(jsonPath("$.url").value(containsString("calendar.events")))
                .andReturn().getResponse().getContentAsString().replaceAll(".*\"url\":\"([^\"]+)\".*", "$1"));
        mockMvc.perform(get("/oauth/callback").param("code", "the-code").param("state", state(url)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("connected")));

        // then
        assertThat(context.callInTenant(tenantId, () -> encryption.decrypt(stored(id).password()))).isEqualTo("refresh-1");
        mockMvc.perform(get("/t/{tenantId}/targets/{id}", tenantId, id).with(member()))
                .andExpect(jsonPath("$.passwordSet").value(true));
        mockMvc.perform(post("/t/{tenantId}/targets/{id}/connect", tenantId, create("GOOGLE_TASKS", "TASK")).with(member()))
                .andExpect(jsonPath("$.url").value(containsString("auth%2Ftasks")));
    }

    @Test
    void thatInvalidGoogleTargetsShouldBeRejected() throws Exception {
        // when / then a kind that does not suit the type, and settings of a CalDAV calendar
        for (var body : List.of(
                "{\"type\": \"GOOGLE_CALENDAR\", \"kind\": \"TASK\", \"name\": \"A\"}",
                "{\"type\": \"GOOGLE_TASKS\", \"kind\": \"APPOINTMENT\", \"name\": \"A\"}",
                "{\"type\": \"GOOGLE_TASKS\", \"kind\": \"TASK\", \"name\": \"A\", \"url\": \"https://93.184.216.34/x/\"}",
                "{\"type\": \"GOOGLE_TASKS\", \"kind\": \"TASK\", \"name\": \"A\", \"username\": \"me\"}",
                "{\"type\": \"GOOGLE_TASKS\", \"kind\": \"TASK\", \"name\": \"A\", \"password\": \"x\"}",
                "{\"kind\": \"TASK\", \"name\": \"A\", \"username\": \"me\", \"password\": \"x\"}",
                "{\"kind\": \"TASK\", \"name\": \"A\", \"url\": \"https://93.184.216.34/x/\", \"password\": \"x\"}")) {
            mockMvc.perform(post("/t/{tenantId}/targets", tenantId).with(member()).contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        // and a CalDAV calendar cannot be connected at Google, nor a Google target updated with an address
        var caldav = create(null, "TASK", ", \"url\": \"https://93.184.216.34/x/\", \"username\": \"me\", \"password\": \"x\"");
        mockMvc.perform(post("/t/{tenantId}/targets/{id}/connect", tenantId, caldav).with(member()))
                .andExpect(status().isBadRequest());
        var google = create("GOOGLE_CALENDAR", "APPOINTMENT");
        mockMvc.perform(put("/t/{tenantId}/targets/{id}", tenantId, google).with(member()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"B\", \"url\": \"https://93.184.216.34/x/\", \"paused\": false, \"version\": 0}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/t/{tenantId}/targets/{id}", tenantId, google).with(member()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"B\", \"paused\": true, \"version\": 0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("B"))
                .andExpect(jsonPath("$.paused").value(true));
    }

    @Test
    void thatAFailingConsentShouldBeAnErrorAndTheTestOfATargetShouldShowWhetherItWorks() throws Exception {
        // given a target that is not connected
        var id = create("GOOGLE_TASKS", "TASK");

        // when / then
        mockMvc.perform(post("/t/{tenantId}/targets/{id}/test", tenantId, id).with(member()))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("not connected")));
        connect(id);
        mockMvc.perform(post("/t/{tenantId}/targets/{id}/test", tenantId, id).with(member()))
                .andExpect(jsonPath("$.success").value(true));
        assertThat(REQUESTS).singleElement().satisfies(request -> assertThat(request)
                .startsWith("GET /tasks/v1/lists/@default Bearer access-1"));
        apiStatus = 404;
        mockMvc.perform(post("/t/{tenantId}/targets/{id}/test", tenantId, id).with(member()))
                .andExpect(jsonPath("$.success").value(false));
        // when Google sends no refresh token, a target stays unconnected
        var calendar = create("GOOGLE_CALENDAR", "APPOINTMENT");
        tokenAnswer = "{}";
        mockMvc.perform(get("/oauth/callback").param("code", "c").param("state", state(URI.create(connectUrl(calendar)))))
                .andExpect(status().isBadRequest());
        assertThat(stored(calendar).password()).isNull();
        tokenAnswer = "{\"refresh_token\": \"refresh-1\", \"access_token\": \"access-1\"}";
        connect(calendar);
        apiStatus = 200;
        mockMvc.perform(post("/t/{tenantId}/targets/{id}/test", tenantId, calendar).with(member()))
                .andExpect(jsonPath("$.success").value(true));
        assertThat(REQUESTS.get(REQUESTS.size() - 1)).startsWith("GET /calendar/v3/calendars/primary Bearer");
    }

    @Test
    void thatAnAppointmentShouldBeWrittenToTheCalendarAndLaterChangesShouldReplaceIt() throws Exception {
        // given
        var target = connected("GOOGLE_CALENDAR", "APPOINTMENT");
        var id = UUID.randomUUID();

        // when
        run(() -> service.collect(Events.appointment(id, 1, owner, "Dentist", false, AppointmentStatusDto.SCHEDULED)));
        run(service::send);
        run(() -> service.collect(Events.appointment(id, 2, owner, "Dentist 2", false, AppointmentStatusDto.SCHEDULED)));
        run(service::send);

        // then
        var hex = id.toString().replace("-", "");
        assertThat(REQUESTS).hasSize(2);
        assertThat(REQUESTS.get(0)).startsWith("POST /calendar/v3/calendars/primary/events Bearer access-1\n")
                .contains("\"summary\":\"Dentist\"", "\"id\":\"" + hex + "\"");
        assertThat(REQUESTS.get(1)).startsWith("PUT /calendar/v3/calendars/primary/events/" + hex + " Bearer").contains("Dentist 2");
        assertThat(sync(target, id)).extracting(TargetSync::status, TargetSync::transferred, TargetSync::externalId)
                .containsExactly(TargetSyncStatus.DONE, true, hex);
    }

    @Test
    void thatATaskShouldBeCreatedWithTheIdOfGoogleKeptAndUpdatedWithIt() throws Exception {
        // given
        var target = connected("GOOGLE_TASKS", "TASK");
        var id = UUID.randomUUID();

        // when
        run(() -> service.collect(Events.task(id, 1, owner, "Taxes", TaskPriorityDto.HIGH, TaskStatusDto.OPEN)));
        run(service::send);
        run(() -> service.collect(Events.task(id, 2, owner, "Taxes done", TaskPriorityDto.HIGH, TaskStatusDto.DONE)));
        run(service::send);

        // then
        assertThat(REQUESTS.stream().filter(request -> !request.startsWith("GET")).toList()).hasSize(2)
                .satisfiesExactly(first -> assertThat(first).startsWith("POST /tasks/v1/lists/@default/tasks Bearer access-1\n"),
                        second -> assertThat(second).startsWith("PATCH /tasks/v1/lists/@default/tasks/google-task-1 Bearer")
                                .contains("\"status\":\"completed\""));
        assertThat(sync(target, id)).extracting(TargetSync::status, TargetSync::externalId)
                .containsExactly(TargetSyncStatus.DONE, "google-task-1");
    }

    @Test
    void thatTheShoppingListShouldGoToAListOfItsOwnAndAFailureOfThatListShouldMakeItWait() throws Exception {
        // given an open item, then a shopping target at Google that is connected
        var id = UUID.randomUUID();
        run(() -> service.collect(Events.shopping(id, 1, "Milk", 1, false, false)));
        var target = connected("GOOGLE_TASKS", "SHOPPING");
        apiStatus = 500;

        // when the list cannot be found
        run(service::send);

        // then the item waits
        assertThat(sync(target, id).status()).isEqualTo(TargetSyncStatus.FAILED);
        assertThat(REQUESTS).singleElement().satisfies(request -> assertThat(request).startsWith("GET /tasks/v1/users/@me/lists "));

        // when it works again
        apiStatus = 200;
        REQUESTS.clear();
        run(() -> service.collect(Events.shopping(id, 2, "Milk", 1, false, false)));
        run(service::send);
        run(() -> service.collect(Events.shopping(id, 3, "Milk", 1, true, false)));
        run(service::send);
        run(() -> service.collect(Events.shopping(id, 3, "Milk", 1, true, true)));
        run(service::send);

        // then the list is made once, the item goes into it, is completed and deleted
        assertThat(REQUESTS.stream().map(request -> request.substring(0, request.indexOf(' ', request.indexOf(' ') + 1)))
                .filter(request -> !request.startsWith("GET"))).containsExactly("POST /tasks/v1/users/@me/lists",
                        "POST /tasks/v1/lists/google-task-1/tasks", "POST /tasks/v1/users/@me/lists",
                        "PATCH /tasks/v1/lists/google-task-1/tasks/google-task-1", "POST /tasks/v1/users/@me/lists",
                        "DELETE /tasks/v1/lists/google-task-1/tasks/google-task-1");
        assertThat(sync(target, id).status()).isEqualTo(TargetSyncStatus.GONE);
    }

    @Test
    void thatATaskDeletedInGoogleShouldBeGoneAndAnUnconnectedTargetShouldSendNothing() throws Exception {
        // given
        var unconnected = create("GOOGLE_TASKS", "TASK", "unconnected");
        var id = UUID.randomUUID();
        run(() -> service.collect(Events.task(id, 1, owner, "Taxes", TaskPriorityDto.HIGH, TaskStatusDto.OPEN)));

        // when it is not connected, nothing is sent
        run(service::send);
        assertThat(REQUESTS).isEmpty();
        connect(unconnected);
        apiStatus = 404;
        run(service::send);

        // then
        assertThat(sync(stored(unconnected), id).status()).isEqualTo(TargetSyncStatus.GONE);
    }

    @Test
    void thatARefreshTokenGoogleRefusesShouldPauseTheTargetAndNotifyTheOwner() throws Exception {
        // given
        var target = connected("GOOGLE_TASKS", "TASK");
        var id = UUID.randomUUID();
        run(() -> service.collect(Events.task(id, 1, owner, "Taxes", TaskPriorityDto.HIGH, TaskStatusDto.OPEN)));
        tokenStatus = 400;

        // when
        run(service::send);

        // then
        assertThat(stored(target.id()).paused()).isTrue();
        assertThat(sync(target, id).status()).isEqualTo(TargetSyncStatus.FAILED);
        assertThat(context.callInTenant(tenantId, () -> notificationRepository.findAll())).singleElement()
                .satisfies(notification -> assertThat(notification.kind()).isEqualTo(NotificationKind.TARGET_RECONNECT));

        // when the member connects it again, it is not paused any more and the notification is resolved
        tokenStatus = 200;
        var url = URI.create(connectUrl(target.id()));
        mockMvc.perform(get("/oauth/callback").param("code", "c").param("state", state(url))).andExpect(status().isOk());
        assertThat(stored(target.id()).paused()).isFalse();
        assertThat(context.callInTenant(tenantId, () -> notificationRepository.findAll())).isEmpty();
        assertThat(sync(target, id)).satisfies(retry -> {
            assertThat(retry.status()).isEqualTo(TargetSyncStatus.FAILED);
            assertThat(retry.attempts()).isZero();
            assertThat(retry.nextAttempt()).isBeforeOrEqualTo(java.time.OffsetDateTime.now());
        });
    }

    @Test
    void thatUnpausingAFailedTargetShouldMakeWhatFailedDueAtOnce() throws Exception {
        // given a target that failed and is paused
        var target = connected("GOOGLE_TASKS", "TASK");
        var id = UUID.randomUUID();
        run(() -> service.collect(Events.task(id, 1, owner, "Taxes", TaskPriorityDto.HIGH, TaskStatusDto.OPEN)));
        tokenStatus = 400;
        run(service::send);
        tokenStatus = 200;
        assertThat(sync(target, id).nextAttempt()).isAfter(java.time.OffsetDateTime.now().plusSeconds(30));

        // when the member unpauses it
        mockMvc.perform(put("/t/{tenantId}/targets/{id}", tenantId, target.id()).with(member())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Google\", \"paused\": false, \"version\": " + stored(target.id()).version() + "}"))
                .andExpect(status().isOk());

        // then it is tried again at once, and a change of the name of a target that was not paused changes nothing
        assertThat(sync(target, id).nextAttempt()).isBeforeOrEqualTo(java.time.OffsetDateTime.now());
        run(service::send);
        assertThat(sync(target, id).status()).isEqualTo(TargetSyncStatus.DONE);
        mockMvc.perform(put("/t/{tenantId}/targets/{id}", tenantId, target.id()).with(member())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Renamed\", \"paused\": false, \"version\": " + stored(target.id()).version() + "}"))
                .andExpect(status().isOk());
    }

    @Test
    void thatAConsentForATargetThatIsDeletedMeanwhileShouldFail() throws Exception {
        // given
        var id = create("GOOGLE_TASKS", "TASK");
        var url = URI.create(connectUrl(id));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .delete("/t/{tenantId}/targets/{id}", tenantId, id).with(member())).andExpect(status().isNoContent());

        // when / then
        mockMvc.perform(get("/oauth/callback").param("code", "c").param("state", state(url))).andExpect(status().isBadRequest());
    }

    @Test
    void thatAnErrorOfGoogleShouldMakeTheTransferWaitWithoutPausingTheTarget() throws Exception {
        // given
        var target = connected("GOOGLE_TASKS", "TASK");
        var id = UUID.randomUUID();
        run(() -> service.collect(Events.task(id, 1, owner, "Taxes", TaskPriorityDto.HIGH, TaskStatusDto.OPEN)));
        apiStatus = 500;

        // when
        run(service::send);

        // then
        assertThat(sync(target, id)).extracting(TargetSync::status, TargetSync::attempts)
                .containsExactly(TargetSyncStatus.FAILED, 1);
        assertThat(stored(target.id()).paused()).isFalse();
    }

    private UUID create(String type, String kind) throws Exception {
        return create(type, kind, "Google");
    }

    private UUID create(String type, String kind, String extra) throws Exception {
        var named = extra.startsWith(",");
        var body = (type == null ? "{" : "{\"type\": \"" + type + "\", ") + "\"kind\": \"" + kind + "\", \"name\": \""
                + (named ? "Caldav" : extra) + "\"" + (named ? extra : "") + "}";
        var response = mockMvc.perform(post("/t/{tenantId}/targets", tenantId).with(member())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(response.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1"));
    }

    private String connectUrl(UUID id) throws Exception {
        return mockMvc.perform(post("/t/{tenantId}/targets/{id}/connect", tenantId, id).with(member()))
                .andReturn().getResponse().getContentAsString().replaceAll(".*\"url\":\"([^\"]+)\".*", "$1");
    }

    private void connect(UUID id) throws Exception {
        mockMvc.perform(get("/oauth/callback").param("code", "c").param("state", state(URI.create(connectUrl(id)))))
                .andExpect(status().isOk());
    }

    /** A connected target of the owner. */
    private Target connected(String type, String kind) throws Exception {
        var id = create(type, kind);
        connect(id);
        REQUESTS.clear();
        return stored(id);
    }

    private static String state(URI url) {
        for (var pair : url.getRawQuery().split("&")) {
            if (pair.startsWith("state=")) {
                return URLDecoder.decode(pair.substring("state=".length()), StandardCharsets.UTF_8);
            }
        }
        throw new IllegalStateException("no state in " + url);
    }

    private Target stored(UUID id) {
        return context.callInTenant(tenantId, () -> targetRepository.findById(id)).orElseThrow();
    }

    private TargetSync sync(Target target, UUID elementId) {
        return context.callInTenant(tenantId, () -> syncRepository.findByTargetIdAndElementId(target.id(), elementId))
                .orElseThrow();
    }

    private void run(Runnable action) {
        context.runInTenant(tenantId, action);
    }

    private RequestPostProcessor member() {
        return jwt().jwt(token -> token.subject(owner)
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER"))));
    }
}
