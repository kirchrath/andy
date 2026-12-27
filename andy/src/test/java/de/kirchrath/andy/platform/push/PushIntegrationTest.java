package de.kirchrath.andy.platform.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.when;

import java.lang.reflect.Type;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;
import tools.jackson.databind.json.JsonMapper;

// As in the prod profile, behind Traefik.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.cors.allowed-origins=https://andy.internal")
@Import(TestcontainersConfig.class)
class PushIntegrationTest {

    private static final String TOKEN = "test-token";
    private static final String USER = "testperson";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    /** A signal as the modules send it: a DTO with an id. */
    record Signal(UUID id) {
    }

    @LocalServerPort
    private int port;

    @Autowired
    private Push push;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantApplicationService tenants;

    @Autowired
    private SimpUserRegistry simpUserRegistry;

    @Autowired
    private KafkaTemplate<UUID, Object> kafkaTemplate;

    @Autowired
    private JsonMapper jsonMapper;

    @Value("${app.kafka.topics.push}")
    private String pushTopic;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private EventPublisher eventPublisher;

    private final WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());

    private UUID member;
    private UUID locked;
    private UUID foreign;

    @BeforeEach
    void setUp() {
        member = UUID.randomUUID();
        locked = UUID.randomUUID();
        foreign = UUID.randomUUID();
        context.runGlobal(() -> {
            tenants.create(member, "Family");
            tenants.create(locked, "Club");
            tenants.lock(locked);
            tenants.create(foreign, "Neighbours");
        });
        when(jwtDecoder.decode(TOKEN)).thenReturn(Jwt.withTokenValue(TOKEN)
                .header("alg", "none")
                .subject(USER)
                .claim("andy_tenants", List.of(
                        Map.of("id", member.toString(), "role", "MEMBER"),
                        Map.of("id", locked.toString(), "role", "OWNER")))
                .build());
        stompClient.setMessageConverter(new JacksonJsonMessageConverter());
    }

    @AfterEach
    void tearDown() {
        stompClient.stop();
    }

    @Test
    void thatASignalForATenantShouldResultIntoItAtTheSubscribedMembers() throws Exception {
        // given
        var session = connect();
        var signals = subscribe(session, "/topic/tenants/" + member + "/tasks");
        var signal = new Signal(UUID.randomUUID());

        // when
        try (var ignored = context.enterTenant(member)) {
            push.toTenant("tasks", signal);
        }

        // then
        assertThat(signals.poll(TIMEOUT.toSeconds(), TimeUnit.SECONDS)).isEqualTo(signal);
    }

    @Test
    void thatASignalForAUserShouldResultIntoItAtTheSessionsOfThatUserOnly() throws Exception {
        // given
        var session = connect();
        var signals = subscribe(session, "/user/queue/tenants/" + member + "/notifications");
        var signal = new Signal(UUID.randomUUID());

        // when
        try (var ignored = context.enterTenant(member)) {
            push.toUser("someone-else", "notifications", new Signal(UUID.randomUUID()));
            push.toUser(USER, "notifications", signal);
        }

        // then
        assertThat(signals.poll(TIMEOUT.toSeconds(), TimeUnit.SECONDS)).isEqualTo(signal);
        assertThat(signals).isEmpty();
    }

    @Test
    void thatASignalOfAnotherInstanceShouldResultIntoItAtTheBrowsersOfThisOne() throws Exception {
        // given
        var session = connect();
        var signals = subscribe(session, "/topic/tenants/" + member + "/tasks");
        var signal = new Signal(UUID.randomUUID());
        var broadcast = new PushBroadcast(UUID.randomUUID(), member, null, "tasks", jsonMapper.valueToTree(signal));

        // when / then
        await().atMost(Duration.ofSeconds(30)).until(() -> {
            // Repeated, because a signal from before this instance listens is not delivered.
            kafkaTemplate.send(pushTopic, member, broadcast);
            return signal.equals(signals.poll(1, TimeUnit.SECONDS));
        });
    }

    @Test
    void thatSubscribingToATenantWithoutMembershipShouldResultIntoAClosedSession() throws Exception {
        assertRejected("/topic/tenants/" + foreign + "/tasks");
    }

    @Test
    void thatSubscribingToALockedTenantShouldResultIntoAClosedSession() throws Exception {
        assertRejected("/topic/tenants/" + locked + "/tasks");
    }

    @Test
    void thatSubscribingToATopicWithoutTenantShouldResultIntoAClosedSession() throws Exception {
        assertRejected("/topic/tenants");
    }

    @Test
    void thatSendingFromTheClientShouldResultIntoAClosedSession() throws Exception {
        // given
        var session = connect();

        // when
        session.send("/topic/tenants/" + member + "/tasks", new Signal(UUID.randomUUID()));

        // then
        await().atMost(TIMEOUT).until(() -> !session.isConnected());
    }

    @Test
    void thatConnectingWithoutTokenShouldResultIntoARejectedHandshake() {
        // given
        var url = "ws://localhost:" + port + "/ws";

        // when / then
        assertThatThrownBy(() -> stompClient.connectAsync(url, new StompSessionHandlerAdapter() {
        }).get(TIMEOUT.toSeconds(), TimeUnit.SECONDS)).isInstanceOf(ExecutionException.class).hasStackTraceContaining("401");
    }

    @Test
    void thatAHandshakeForwardedByTraefikFromTheAllowedOriginShouldResultIntoAConnectedSession() throws Exception {
        // given
        // Traefik forwards the WebSocket handshake with X-Forwarded-Proto wss, which never matches the https origin.
        var headers = new WebSocketHttpHeaders();
        headers.setOrigin("https://andy.internal");
        headers.add("X-Forwarded-Proto", "wss");
        headers.add("X-Forwarded-Host", "andy.internal");

        // when
        var session = stompClient.connectAsync("ws://localhost:" + port + "/ws?access_token=" + TOKEN, headers,
                new StompSessionHandlerAdapter() {
                }).get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);

        // then
        assertThat(session.isConnected()).isTrue();
    }

    private void assertRejected(String destination) throws Exception {
        // given
        var session = connect();

        // when
        session.subscribe(destination, handler(new LinkedBlockingQueue<>()));

        // then
        await().atMost(TIMEOUT).until(() -> !session.isConnected());
        assertThat(simpUserRegistry.findSubscriptions(subscription -> destination.equals(subscription.getDestination())))
                .isEmpty();
    }

    private StompSession connect() throws Exception {
        return stompClient.connectAsync("ws://localhost:" + port + "/ws?access_token=" + TOKEN,
                new StompSessionHandlerAdapter() {
                }).get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }

    private BlockingQueue<Signal> subscribe(StompSession session, String destination) {
        var signals = new LinkedBlockingQueue<Signal>();
        session.subscribe(destination, handler(signals));
        // The subscription is registered asynchronously; signals sent before would be lost.
        await().atMost(TIMEOUT).until(() -> !simpUserRegistry.findSubscriptions(subscription ->
                destination.equals(subscription.getDestination())).isEmpty());
        return signals;
    }

    private StompFrameHandler handler(BlockingQueue<Signal> signals) {
        return new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return Signal.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                signals.add((Signal) payload);
            }
        };
    }
}
