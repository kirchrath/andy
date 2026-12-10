package de.kirchrath.andy.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.oauthapp.data.entity.OAuthApplication;
import de.kirchrath.andy.oauthapp.data.repository.OAuthApplicationRepository;
import de.kirchrath.andy.platform.api.OAuthProvider;
import de.kirchrath.andy.notification.data.repository.NotificationRepository;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.source.data.entity.Source;
import de.kirchrath.andy.source.data.entity.SourceType;
import de.kirchrath.andy.source.data.repository.SourceCursorRepository;
import de.kirchrath.andy.source.data.repository.SourceRepository;
import de.kirchrath.andy.source.outbound.FetchResult;
import de.kirchrath.andy.source.outbound.ImapAccount;
import de.kirchrath.andy.source.outbound.ImapMailClient;
import de.kirchrath.andy.platform.api.HostPolicy;
import de.kirchrath.andy.source.services.SourcePollApplicationService;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** Connecting a source of Gmail or Microsoft: the consent address, the callback, tokens and what happens when they fail. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class SourceOAuthIntegrationTest {

    private static final HttpServer TOKEN_SERVER = tokenServer();
    private static volatile int tokenStatus = 200;
    private static volatile String eventsAnswer = "{\"items\": []}";
    private static volatile String tasksAnswer = "{\"items\": []}";
    private static volatile String tokenAnswer = "{\"refresh_token\": \"refresh-1\", \"access_token\": \"access-1\"}";

    private static HttpServer tokenServer() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/token", exchange -> {
                exchange.getRequestBody().readAllBytes();
                var bytes = tokenAnswer.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(tokenStatus, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.createContext("/calendar/v3/calendars/primary/events", exchange -> answer(exchange, eventsAnswer));
            server.createContext("/tasks/v1/lists/@default/tasks", exchange -> answer(exchange, tasksAnswer));
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void answer(com.sun.net.httpserver.HttpExchange exchange, String body) throws IOException {
        var bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    @DynamicPropertySource
    static void tokenUrl(DynamicPropertyRegistry registry) {
        registry.add("app.oauth.providers.google.token-url",
                () -> "http://127.0.0.1:" + TOKEN_SERVER.getAddress().getPort() + "/token");
        registry.add("app.oauth.providers.google.api-url",
                () -> "http://127.0.0.1:" + TOKEN_SERVER.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        TOKEN_SERVER.stop(0);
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
    private SourceRepository sourceRepository;

    @Autowired
    private SourceCursorRepository cursorRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private SourcePollApplicationService pollService;

    @Autowired
    private de.kirchrath.andy.platform.api.OAuthState oauthState;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private Push push;

    @MockitoBean
    private HostPolicy hostPolicy;

    @MockitoBean
    private ImapMailClient imapClient;

    private UUID tenantId;
    private final String owner = UUID.randomUUID().toString();

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        context.runInTenant(tenantId, () -> oauthApplicationRepository.save(OAuthApplication.builder()
                .provider(OAuthProvider.GOOGLE).clientId("google-client").clientSecret(encryption.encrypt("google-secret")).build()));
        tokenStatus = 200;
        eventsAnswer = "{\"items\": []}";
        tasksAnswer = "{\"items\": []}";
        tokenAnswer = "{\"refresh_token\": \"refresh-1\", \"access_token\": \"access-1\"}";
        clearInvocations(imapClient, eventPublisher, push);
    }

    @Test
    void thatAGmailSourceShouldGetItsFixedHostAndConnectThroughTheConsent() throws Exception {
        // given
        var id = create("MAIL_GMAIL");

        // then
        var stored = stored(id);
        assertThat(stored).extracting(Source::host, Source::port, Source::mailbox, Source::password)
                .containsExactly("imap.gmail.com", 993, "INBOX", null);
        mockMvc.perform(get("/t/{tenantId}/sources/{id}", tenantId, id).with(member()))
                .andExpect(jsonPath("$.passwordSet").value(false));

        // when the member starts connecting
        var url = URI.create(mockMvc.perform(post("/t/{tenantId}/sources/{id}/connect", tenantId, id).with(member()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value(org.hamcrest.Matchers.startsWith("https://accounts.google.com/")))
                .andReturn().getResponse().getContentAsString().replaceAll(".*\"url\":\"([^\"]+)\".*", "$1"));
        var state = state(url);

        // and the provider leads the browser back
        mockMvc.perform(get("/oauth/callback").param("code", "the-code").param("state", state))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("connected")));

        // then
        assertThat(context.callInTenant(tenantId, () -> encryption.decrypt(stored(id).password()))).isEqualTo("refresh-1");
        mockMvc.perform(get("/t/{tenantId}/sources/{id}", tenantId, id).with(member()))
                .andExpect(jsonPath("$.passwordSet").value(true));
    }

    @Test
    void thatAConnectedSourceShouldBeReadWithAFreshAccessTokenAndAnUnconnectedOneNot() throws Exception {
        // given
        var unconnected = create("MAIL_GMAIL");
        var connected = create("MAIL_GMAIL");
        connect(connected);
        org.mockito.Mockito.when(imapClient.fetch(any(), any(), any(), org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(new FetchResult(1L, 0L, List.of()));

        // when
        context.runInTenant(tenantId, pollService::poll);

        // then
        var account = ArgumentCaptor.forClass(ImapAccount.class);
        verify(imapClient).fetch(account.capture(), any(), any(), org.mockito.ArgumentMatchers.anyLong());
        assertThat(account.getValue()).extracting(ImapAccount::password, ImapAccount::oauth, ImapAccount::host)
                .containsExactly("access-1", true, "imap.gmail.com");
        assertThat(context.callInTenant(tenantId, () -> cursorRepository.findBySourceId(unconnected))).isEmpty();
    }

    @Test
    void thatARefusedRefreshTokenShouldAskTheMemberToConnectAgain() throws Exception {
        // given
        var id = create("MAIL_GMAIL");
        connect(id);
        tokenStatus = 400;

        // when
        context.runInTenant(tenantId, pollService::poll);

        // then
        assertThat(context.callInTenant(tenantId, () -> notificationRepository.findAll())).hasSize(1);
    }

    @Test
    void thatTestingAnOAuthSourceShouldNeedTheConnection() throws Exception {
        // given
        var id = create("MAIL_GMAIL");

        // when / then
        mockMvc.perform(post("/t/{tenantId}/sources/{id}/test", tenantId, id).with(member()))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("The source is not connected yet"));

        // when
        connect(id);

        // then
        mockMvc.perform(post("/t/{tenantId}/sources/{id}/test", tenantId, id).with(member()))
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void thatACallbackWithAWrongStateOrCodeShouldChangeNothing() throws Exception {
        // given
        var id = create("MAIL_GMAIL");
        var state = state(URI.create(connectUrl(id)));
        var otherTenant = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(otherTenant, "Other"));
        var foreign = state.replaceFirst("^[^.]*", java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                (otherTenant + "|" + id + "|9999999999|" + owner).getBytes(StandardCharsets.UTF_8)));

        // when / then
        mockMvc.perform(get("/oauth/callback").param("state", state)).andExpect(status().isBadRequest());
        mockMvc.perform(get("/oauth/callback").param("code", "c")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/oauth/callback").param("code", "c").param("state", "garbage"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/oauth/callback").param("code", "c").param("state", foreign)).andExpect(status().isBadRequest());
        var unknownSource = oauthState.create(tenantId, "source", UUID.randomUUID(), owner);
        mockMvc.perform(get("/oauth/callback").param("code", "c").param("state", unknownSource))
                .andExpect(status().isBadRequest());
        var unknownPurpose = oauthState.create(tenantId, "unknown", id, owner);
        mockMvc.perform(get("/oauth/callback").param("code", "c").param("state", unknownPurpose))
                .andExpect(status().isBadRequest());
        tokenAnswer = "{}";
        mockMvc.perform(get("/oauth/callback").param("code", "c").param("state", state)).andExpect(status().isBadRequest());
        assertThat(stored(id).password()).isNull();
    }

    @Test
    void thatOnlyASourceOfAProviderThatIsSetUpCanBeConnected() throws Exception {
        // given
        var microsoft = create("MAIL_MICROSOFT");
        var imap = context.callInTenant(tenantId, () -> sourceRepository.save(Source.builder().owner(owner)
                .type(SourceType.MAIL_IMAP).name("Mails").host("h").port(993).username("me")
                .password(encryption.encrypt("x")).mailbox("INBOX").since(LocalDate.now()).build())).id();

        // when / then
        assertThat(stored(microsoft).host()).isEqualTo("outlook.office365.com");
        mockMvc.perform(post("/t/{tenantId}/sources/{id}/connect", tenantId, microsoft).with(member()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/t/{tenantId}/sources/{id}/connect", tenantId, imap).with(member()))
                .andExpect(status().isBadRequest());
        for (var password : List.of("", ", \"password\": \" \"")) {
            mockMvc.perform(post("/t/{tenantId}/sources", tenantId).with(member()).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"type\": \"MAIL_IMAP\", \"name\": \"a\", \"host\": \"93.184.216.34\", \"username\": \"me\","
                            + " \"since\": \"2026-11-08\"" + password + "}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void thatAGoogleCalendarShouldResultIntoEventsOnlyForWhatChanged() throws Exception {
        // given
        var id = create("CALENDAR_GOOGLE");
        connect(id);
        assertThat(stored(id)).extracting(Source::host, Source::url, Source::port).containsExactly(null, null, null);
        var day = LocalDate.now().plusDays(5);
        eventsAnswer = events("Dentist", day);
        tasksAnswer = "{\"items\": [{\"id\": \"t1\", \"title\": \"Taxes\", \"status\": \"needsAction\"}]}";

        // when
        context.runInTenant(tenantId, pollService::poll);

        // then
        assertThat(published("andy_source_appointment")).hasSize(1);
        assertThat(published("andy_source_task")).hasSize(1);

        // when nothing changed
        clearInvocations(eventPublisher);
        context.runInTenant(tenantId, pollService::poll);

        // then
        assertThat(published("andy_source_appointment")).isEmpty();
        assertThat(published("andy_source_task")).isEmpty();

        // when the event changed and the task is gone
        eventsAnswer = events("Dentist changed", day);
        tasksAnswer = "{\"items\": []}";
        context.runInTenant(tenantId, pollService::poll);

        // then
        assertThat(published("andy_source_appointment")).singleElement().satisfies(event -> {
            assertThat(((de.kirchrath.andy.source.api.SourceAppointmentEventDto) event).title()).isEqualTo("Dentist changed");
            assertThat(((de.kirchrath.andy.source.api.SourceAppointmentEventDto) event).revision()).isEqualTo(2);
        });
        assertThat(published("andy_source_task")).singleElement().satisfies(
                event -> assertThat(((de.kirchrath.andy.source.api.SourceTaskEventDto) event).deleted()).isTrue());

        // and testing the source reads the calendar
        mockMvc.perform(post("/t/{tenantId}/sources/{id}/test", tenantId, id).with(member()))
                .andExpect(jsonPath("$.success").value(true));
    }

    private static String events(String title, LocalDate day) {
        return "{\"items\": [{\"id\": \"e1\", \"summary\": \"" + title + "\", \"start\": {\"date\": \"" + day
                + "\"}, \"end\": {\"date\": \"" + day.plusDays(1) + "\"}}]}";
    }

    private List<Object> published(String topic) {
        var captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, org.mockito.Mockito.atLeast(0)).publish(org.mockito.ArgumentMatchers.eq(topic), any(),
                captor.capture());
        return captor.getAllValues();
    }

    private UUID create(String type) throws Exception {
        var response = mockMvc.perform(post("/t/{tenantId}/sources", tenantId).with(member())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\": \"" + type + "\", \"name\": \"Mail\", \"username\": \"me@example.org\","
                                + " \"since\": \"2026-11-08\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(response.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1"));
    }

    private String connectUrl(UUID id) throws Exception {
        return mockMvc.perform(post("/t/{tenantId}/sources/{id}/connect", tenantId, id).with(member()))
                .andReturn().getResponse().getContentAsString().replaceAll(".*\"url\":\"([^\"]+)\".*", "$1");
    }

    private void connect(UUID id) throws Exception {
        mockMvc.perform(get("/oauth/callback").param("code", "c").param("state", state(URI.create(connectUrl(id)))))
                .andExpect(status().isOk());
    }

    private static String state(URI url) {
        for (var pair : url.getRawQuery().split("&")) {
            if (pair.startsWith("state=")) {
                return URLDecoder.decode(pair.substring("state=".length()), StandardCharsets.UTF_8);
            }
        }
        throw new IllegalStateException("no state in " + url);
    }

    private Source stored(UUID id) {
        return context.callInTenant(tenantId, () -> sourceRepository.findById(id)).orElseThrow();
    }

    private RequestPostProcessor member() {
        return jwt().jwt(token -> token.subject(owner)
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER"))));
    }
}
