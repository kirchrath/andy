package de.kirchrath.andy.local;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

class WebSocketProxyTest {

    private static ConfigurableApplicationContext upstream;
    private static ConfigurableApplicationContext gateway;
    private static int gatewayPort;

    @BeforeAll
    static void startGateway() {
        upstream = EchoUpstream.start();
        var upstreamPort = Integer.parseInt(upstream.getEnvironment().getProperty("local.server.port"));
        gateway = GatewayApplication.start(new ServicePorts(Map.of("echo", upstreamPort)), 0, "", () -> { });
        gatewayPort = Integer.parseInt(gateway.getEnvironment().getProperty("local.server.port"));
    }

    @AfterAll
    static void stopGateway() {
        gateway.close();
        upstream.close();
    }

    /** Collects what the browser side receives. */
    private static final class Browser extends AbstractWebSocketHandler {

        final BlockingQueue<Object> received = new LinkedBlockingQueue<>();
        volatile CloseStatus closed;

        @Override
        protected void handleTextMessage(WebSocketSession session, TextMessage message) {
            received.add(message.getPayload());
        }

        @Override
        protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) {
            received.add(message.getPayload());
        }

        @Override
        public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
            closed = status;
        }
    }

    private static WebSocketSession connect(String path, Browser browser, String origin) throws Exception {
        var headers = new WebSocketHttpHeaders();
        headers.setSecWebSocketProtocol("v12.stomp");
        if (origin != null) {
            headers.setOrigin(origin);
        }
        return new StandardWebSocketClient()
                .execute(browser, headers, URI.create("ws://127.0.0.1:" + gatewayPort + path))
                .get(10, TimeUnit.SECONDS);
    }

    @Test
    void thatMessagesInBothDirectionsShouldPassTheGatewayWithQueryAndProtocol() throws Exception {
        // given
        var browser = new Browser();
        var session = connect("/api/andy-echo/ws?access_token=t0k", browser, "http://127.0.0.1:" + gatewayPort);

        // when
        session.sendMessage(new TextMessage("hello"));
        session.sendMessage(new BinaryMessage(new byte[] {1, 2, 3}));

        // then
        assertThat(browser.received.poll(10, TimeUnit.SECONDS)).isEqualTo("echo:hello");
        assertThat(((ByteBuffer) browser.received.poll(10, TimeUnit.SECONDS)).remaining()).isEqualTo(3);
        assertThat(session.getAcceptedProtocol()).isEqualTo("v12.stomp");
        assertThat(EchoUpstream.QUERIES).contains("access_token=t0k");
        session.close();
        await().untilAsserted(() -> assertThat(EchoUpstream.CLOSED).isNotEmpty());
    }

    @Test
    void thatAConnectionWithoutQueryAndProtocolShouldWorkToo() throws Exception {
        // given
        var browser = new Browser();
        var session = new StandardWebSocketClient()
                .execute(browser, new WebSocketHttpHeaders(), URI.create("ws://127.0.0.1:" + gatewayPort + "/api/andy-echo/ws"))
                .get(10, TimeUnit.SECONDS);

        // when
        session.sendMessage(new TextMessage("plain"));

        // then
        assertThat(browser.received.poll(10, TimeUnit.SECONDS)).isEqualTo("echo:plain");
        session.close();
    }

    @Test
    void thatTheServiceClosingTheConnectionShouldCloseTheBrowserSide() throws Exception {
        // given
        var browser = new Browser();
        var session = connect("/api/andy-echo/ws", browser, null);

        // when
        session.sendMessage(new TextMessage("close"));

        // then
        await().untilAsserted(() -> assertThat(browser.closed).isNotNull());
    }

    @Test
    void thatAnUnknownServiceShouldBeClosed() throws Exception {
        // given
        var browser = new Browser();

        // when
        connect("/api/andy-nope/ws", browser, null);

        // then
        await().untilAsserted(() -> assertThat(browser.closed).isEqualTo(CloseStatus.NOT_ACCEPTABLE));
    }

    @Test
    void thatAForeignOriginShouldBeRefusedAtTheHandshake() {
        // when / then
        assertThatThrownBy(() -> connect("/api/andy-echo/ws", new Browser(), "http://evil.example"))
                .hasMessageContaining("403");
    }

    @Test
    void thatClosingASessionWithoutUpstreamShouldDoNothing() {
        // given
        var proxy = new WebSocketProxy(new ServicePorts(Map.of()));
        var session = mock(WebSocketSession.class);
        org.mockito.Mockito.when(session.getId()).thenReturn("no-upstream");

        // when / then
        proxy.afterConnectionClosed(session, CloseStatus.NORMAL);
    }

    @Test
    void thatTextInPartsShouldBeSentToTheBrowserWhole() throws Exception {
        // given
        var session = mock(WebSocketSession.class);
        var upstream = new WebSocketProxy.Upstream(session);
        var socket = mock(java.net.http.WebSocket.class);

        // when
        upstream.onText(socket, "hel", false);
        upstream.onText(socket, "lo", true);
        upstream.onBinary(socket, ByteBuffer.wrap(new byte[] {1}), true);

        // then
        verify(session).sendMessage(new TextMessage("hello"));
        verify(session).sendMessage(any(BinaryMessage.class));
        verify(socket, org.mockito.Mockito.times(3)).request(1);
    }

    @Test
    void thatClosingOrFailingUpstreamShouldCloseTheBrowserSide() throws Exception {
        // given
        var session = mock(WebSocketSession.class);
        var upstream = new WebSocketProxy.Upstream(session);
        var socket = mock(java.net.http.WebSocket.class);

        // when
        upstream.onClose(socket, 1000, "bye");
        upstream.onError(socket, new IOException("broken"));

        // then
        verify(session, org.mockito.Mockito.times(2)).close();
    }

    @Test
    void thatASendFailureOrCloseFailureShouldNotEscape() throws Exception {
        // given
        var session = mock(WebSocketSession.class);
        doThrow(new IOException("gone")).when(session).sendMessage(any(WebSocketMessage.class));
        doThrow(new IOException("gone")).when(session).close();
        var upstream = new WebSocketProxy.Upstream(session);

        // when
        upstream.onText(mock(java.net.http.WebSocket.class), "x", true);

        // then
        verify(session).close();
        verify(session, never()).sendMessage(new TextMessage("other"));
    }
}
