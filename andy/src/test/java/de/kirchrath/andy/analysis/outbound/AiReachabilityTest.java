package de.kirchrath.andy.analysis.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.analysis.config.AnalysisProperties;
import de.kirchrath.andy.analysis.dto.AiProviderTypeDto;

class AiReachabilityTest {

    private final AiReachability reachability = reachability(Duration.ofSeconds(1));

    private static AiReachability reachability(Duration timeout) {
        var properties = mock(AnalysisProperties.class);
        when(properties.reachTimeout()).thenReturn(timeout);
        return new AiReachability(properties);
    }

    @Test
    void thatAnyAnswerShouldResultIntoReachable() throws IOException {
        // given
        var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        server.start();

        // when
        var result = reachability.check(AiProviderTypeDto.OLLAMA, "http://127.0.0.1:" + server.getAddress().getPort());

        // then
        assertThat(result).isEqualTo(Reachability.REACHABLE);
        server.stop(0);
    }

    @Test
    void thatNobodyListeningShouldResultIntoNotReachable() throws IOException {
        // given
        int port;
        try (var socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = socket.getLocalPort();
        }

        // when
        var result = reachability.check(AiProviderTypeDto.OLLAMA, "http://127.0.0.1:" + port);

        // then
        assertThat(result).isEqualTo(Reachability.NOT_REACHABLE);
    }

    @Test
    void thatANameNobodyKnowsShouldResultIntoAnUnknownAddress() {
        // when
        var result = reachability.check(AiProviderTypeDto.OLLAMA, "http://no-such-host.invalid:11434");

        // then
        assertThat(result).isEqualTo(Reachability.ADDRESS_UNKNOWN);
    }

    @Test
    void thatAConnectionThatIsNotAcceptedInTimeShouldResultIntoNotReachable() {
        // given
        var impatient = reachability(Duration.ofNanos(1));

        // when
        var result = impatient.check(AiProviderTypeDto.OLLAMA, "http://127.0.0.1:1");

        // then
        assertThat(result).isEqualTo(Reachability.NOT_REACHABLE);
    }

    @Test
    void thatAConnectedProviderWithoutAnswerShouldResultIntoReachable() throws IOException {
        // given
        try (var silent = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            // when
            var result = reachability.check(AiProviderTypeDto.OLLAMA, "http://127.0.0.1:" + silent.getLocalPort());

            // then
            assertThat(result).isEqualTo(Reachability.REACHABLE);
        }
    }

    @Test
    void thatAnAddressThatIsNoneShouldResultIntoReachableSoThatTheAnalysisNamesTheReason() {
        // when
        var result = reachability.check(AiProviderTypeDto.OLLAMA, "no address");

        // then
        assertThat(result).isEqualTo(Reachability.REACHABLE);
    }

    @Test
    void thatAnInterruptionShouldResultIntoReachableAndTheThreadStillInterrupted() {
        // given
        Thread.currentThread().interrupt();

        // when
        var result = reachability.check(AiProviderTypeDto.OLLAMA, null);

        // then
        assertThat(Thread.interrupted()).isTrue();
        assertThat(result).isEqualTo(Reachability.REACHABLE);
    }

    @ParameterizedTest
    @CsvSource({"OLLAMA,http://localhost:11434", "ANTHROPIC,https://api.anthropic.com", "OPENAI,https://api.openai.com"})
    void thatATypeShouldResultIntoItsDefaultAddress(AiProviderTypeDto type, String expected) {
        // when
        var url = AiReachability.defaultUrl(type);

        // then
        assertThat(url).isEqualTo(expected);
    }
}
