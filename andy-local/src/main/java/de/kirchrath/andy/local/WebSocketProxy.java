package de.kirchrath.andy.local;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

/** Connects the WebSocket of the browser with the WebSocket of the service (STOMP) and passes every message on. */
final class WebSocketProxy extends AbstractWebSocketHandler implements org.springframework.web.socket.SubProtocolCapable {

    private final HttpClient client = HttpClient.newHttpClient();
    private final ServicePorts ports;
    private final ConcurrentMap<String, CompletableFuture<WebSocket>> upstreams = new ConcurrentHashMap<>();

    WebSocketProxy(ServicePorts ports) {
        this.ports = ports;
    }

    /** The sub-protocols of STOMP; the service decides which one it speaks. */
    @Override
    public java.util.List<String> getSubProtocols() {
        return java.util.List.of("v12.stomp", "v11.stomp", "v10.stomp");
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        var path = session.getUri().getPath();
        // The gateway registers this handler only for /api/andy/ws and /api/andy-<service>/ws.
        var parts = path.split("/", 4);
        var port = ports.of(ServicePorts.service(parts[2]));
        if (port == null) {
            session.close(CloseStatus.NOT_ACCEPTABLE);
            return;
        }
        var query = session.getUri().getRawQuery();
        var target = URI.create("ws://127.0.0.1:" + port + "/" + parts[3] + (query == null ? "" : "?" + query));
        var builder = client.newWebSocketBuilder();
        if (org.springframework.util.StringUtils.hasText(session.getAcceptedProtocol())) {
            builder.subprotocols(session.getAcceptedProtocol());
        }
        upstreams.put(session.getId(), builder.buildAsync(target, new Upstream(session)));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        upstream(session).thenCompose(upstream -> upstream.sendText(message.getPayload(), true));
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) {
        upstream(session).thenCompose(upstream -> upstream.sendBinary(message.getPayload(), true));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        var upstream = upstreams.remove(session.getId());
        if (upstream != null) {
            upstream.thenAccept(socket -> socket.sendClose(WebSocket.NORMAL_CLOSURE, ""));
        }
    }

    private CompletableFuture<WebSocket> upstream(WebSocketSession session) {
        return upstreams.get(session.getId());
    }

    /** Passes the messages of the service on to the browser. */
    static final class Upstream implements WebSocket.Listener {

        private final WebSocketSession session;
        private final StringBuilder text = new StringBuilder();

        Upstream(WebSocketSession session) {
            this.session = session;
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            text.append(data);
            if (last) {
                var message = text.toString();
                text.setLength(0);
                send(new TextMessage(message));
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
            send(new BinaryMessage(data, last));
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            closeSession();
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            closeSession();
        }

        private void send(org.springframework.web.socket.WebSocketMessage<?> message) {
            try {
                synchronized (session) {
                    session.sendMessage(message);
                }
            } catch (java.io.IOException exception) {
                closeSession();
            }
        }

        private void closeSession() {
            try {
                session.close();
            } catch (java.io.IOException exception) {
                // already closed
            }
        }
    }
}
