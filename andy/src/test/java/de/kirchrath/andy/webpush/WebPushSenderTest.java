package de.kirchrath.andy.webpush;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.platform.api.HostNotAllowedException;
import de.kirchrath.andy.platform.api.HostPolicy;
import de.kirchrath.andy.webpush.config.WebPushProperties;
import de.kirchrath.andy.webpush.dto.WebPushSubscriptionDto;
import de.kirchrath.andy.webpush.outbound.VapidKeyGenerator;
import de.kirchrath.andy.webpush.outbound.WebPushSender;
import de.kirchrath.andy.webpush.outbound.WebPushSender.Result;

/** A JDK HTTP server plays the push service of a browser. */
class WebPushSenderTest {

    private final HostPolicy hostPolicy = mock(HostPolicy.class);
    private final WebPushSender sender = new WebPushSender(new WebPushProperties("https://andy.internal", Duration.ofHours(1)), hostPolicy);
    private final VapidKeyGenerator generator = new VapidKeyGenerator();
    private final AtomicReference<com.sun.net.httpserver.Headers> headers = new AtomicReference<>();
    private final AtomicReference<byte[]> body = new AtomicReference<>();
    private HttpServer server;
    private int status;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/push", exchange -> {
            headers.set(exchange.getRequestHeaders());
            body.set(exchange.getRequestBody().readAllBytes());
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private WebPushSubscriptionDto browser(String endpoint) {
        var auth = new byte[16];
        new SecureRandom().nextBytes(auth);
        return new WebPushSubscriptionDto(endpoint, generator.generate().publicKey(), Base64.getUrlEncoder().withoutPadding().encodeToString(auth));
    }

    private Result send(WebPushSubscriptionDto subscription) {
        var keys = generator.generate();
        return sender.send(keys.publicKey(), keys.privateKey(), subscription, "{\"kind\":\"SOURCE_RECONNECT\"}");
    }

    @Test
    void thatAMessageShouldReachThePushServiceEncryptedAndSignedAndAnAcceptedOneBeSent() {
        // given
        status = 201;

        // when
        var result = send(browser("http://127.0.0.1:" + server.getAddress().getPort() + "/push"));

        // then
        assertThat(result).isEqualTo(Result.SENT);
        assertThat(headers.get().getFirst("Authorization")).startsWith("vapid t=");
        assertThat(headers.get().getFirst("Content-Encoding")).isEqualTo("aes128gcm");
        assertThat(headers.get().getFirst("TTL")).isEqualTo("3600");
        assertThat(new String(body.get())).doesNotContain("SOURCE_RECONNECT");
    }

    @Test
    void thatASubscriptionThatIsGoneOrRefusedShouldBeTold() {
        // when / then
        status = 410;
        assertThat(send(browser("http://127.0.0.1:" + server.getAddress().getPort() + "/push"))).isEqualTo(Result.GONE);
        status = 404;
        assertThat(send(browser("http://127.0.0.1:" + server.getAddress().getPort() + "/push"))).isEqualTo(Result.GONE);
        status = 500;
        assertThat(send(browser("http://127.0.0.1:" + server.getAddress().getPort() + "/push"))).isEqualTo(Result.FAILED);
    }

    @Test
    void thatAnUnreachableServiceOrBrokenKeysShouldFailAndAForbiddenHostMeanGone() {
        // when / then
        assertThat(send(browser("http://127.0.0.1:1/push"))).isEqualTo(Result.FAILED);
        assertThat(send(new WebPushSubscriptionDto("http://127.0.0.1:" + server.getAddress().getPort() + "/push", "bad", "bad")))
                .isEqualTo(Result.FAILED);

        // given
        doThrow(new HostNotAllowedException("not public")).when(hostPolicy).check("127.0.0.1");

        // when / then
        assertThat(send(browser("http://127.0.0.1:" + server.getAddress().getPort() + "/push"))).isEqualTo(Result.GONE);
    }
}
