package de.kirchrath.andy.local;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.SubProtocolCapable;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

/** A service with a WebSocket for the tests: it answers every message with {@code echo:<message>}. */
@Configuration(proxyBeanMethods = false)
@EnableAutoConfiguration
@EnableWebSocket
class EchoUpstream implements WebSocketConfigurer {

    static final List<String> QUERIES = new CopyOnWriteArrayList<>();
    static final List<String> CLOSED = new CopyOnWriteArrayList<>();

    static ConfigurableApplicationContext start() {
        return new SpringApplicationBuilder(EchoUpstream.class)
                .properties("server.port=0", "server.address=127.0.0.1")
                .run();
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(new Echo(), "/ws").setAllowedOrigins("*");
    }

    static final class Echo extends AbstractWebSocketHandler implements SubProtocolCapable {

        @Override
        public List<String> getSubProtocols() {
            return List.of("v12.stomp");
        }

        @Override
        public void afterConnectionEstablished(WebSocketSession session) {
            QUERIES.add(String.valueOf(session.getUri().getQuery()));
        }

        @Override
        protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
            if (message.getPayload().equals("close")) {
                session.close();
            } else {
                session.sendMessage(new TextMessage("echo:" + message.getPayload()));
            }
        }

        @Override
        protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) throws Exception {
            session.sendMessage(new BinaryMessage(message.getPayload()));
        }

        @Override
        public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
            CLOSED.add(session.getId());
        }
    }
}
