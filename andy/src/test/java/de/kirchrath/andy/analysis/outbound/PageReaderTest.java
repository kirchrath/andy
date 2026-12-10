package de.kirchrath.andy.analysis.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import de.kirchrath.andy.analysis.config.AnalysisPageProperties;
import de.kirchrath.andy.analysis.exception.PageUnavailableException;
import de.kirchrath.andy.platform.api.HostNotAllowedException;
import de.kirchrath.andy.platform.api.HostPolicy;

class PageReaderTest {

    private static HttpServer server;
    private static String base;

    private final HostPolicy hostPolicy = mock(HostPolicy.class);
    private final PageReader reader = new PageReader(hostPolicy, new AnalysisPageProperties(Duration.ofSeconds(5), 2000, 2));

    @BeforeAll
    static void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/html", exchange -> answer(exchange, 200, "text/html; charset=utf-8",
                "<html><head><title>Roof</title></head><body><p>Renovation in May</p><p>Call the roofer</p><script>x()</script></body></html>"));
        server.createContext("/untyped", exchange -> answer(exchange, 200, null, "<p>No type given</p>"));
        server.createContext("/plain", exchange -> answer(exchange, 200, "text/plain", "  Just text  "));
        server.createContext("/notitle", exchange -> answer(exchange, 200, "text/html", "<p>Only body</p>"));
        server.createContext("/pdf", exchange -> answer(exchange, 200, "application/pdf", "%PDF"));
        server.createContext("/empty", exchange -> answer(exchange, 200, "text/html", "<html><body> </body></html>"));
        server.createContext("/missing", exchange -> answer(exchange, 404, "text/html", "gone"));
        server.createContext("/big", exchange -> answer(exchange, 200, "text/plain", "a".repeat(5000)));
        server.createContext("/redirect", exchange -> redirect(exchange, "/html"));
        server.createContext("/loop", exchange -> redirect(exchange, "/loop"));
        server.createContext("/nowhere", exchange -> redirect(exchange, null));
        server.createContext("/nohost", exchange -> redirect(exchange, "http:///x"));
        server.createContext("/xhtml", exchange -> answer(exchange, 200, "application/xhtml+xml", "<html><body><p>Strict</p></body></html>"));
        server.createContext("/invalid", exchange -> redirect(exchange, "http://[bad"));
        server.createContext("/cut", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "text/plain");
            exchange.sendResponseHeaders(200, 100);
            exchange.getResponseBody().write("short".getBytes(StandardCharsets.UTF_8));
            exchange.getResponseBody().flush();
            exchange.close();
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    private static void answer(HttpExchange exchange, int status, String type, String body) throws IOException {
        var bytes = body.getBytes(StandardCharsets.UTF_8);
        if (type != null) {
            exchange.getResponseHeaders().add("Content-Type", type);
        }
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static void redirect(HttpExchange exchange, String location) throws IOException {
        if (location != null) {
            exchange.getResponseHeaders().add("Location", location);
        }
        exchange.sendResponseHeaders(302, -1);
        exchange.close();
    }

    private String read(String path) {
        when(hostPolicy.allowsScheme(any())).thenReturn(true);
        return reader.read(URI.create(base + path));
    }

    @Test
    void thatAnHtmlPageShouldResultIntoItsTitleAndTextWithoutScripts() {
        // when
        var text = read("/html");

        // then
        assertThat(text).isEqualTo("Roof\n\nRenovation in May\nCall the roofer");
    }

    @Test
    void thatPlainTextAPageWithoutTypeAndAPageWithoutTitleShouldBeRead() {
        // when / then
        assertThat(read("/plain")).isEqualTo("Just text");
        assertThat(read("/untyped")).isEqualTo("No type given");
        assertThat(read("/notitle")).isEqualTo("Only body");
        assertThat(read("/xhtml")).isEqualTo("Strict");
    }

    @Test
    void thatARedirectShouldBeFollowedAndChecked() {
        // when / then
        assertThat(read("/redirect")).startsWith("Roof");
    }

    @Test
    void thatTooMuchTextShouldBeCutOff() {
        // when / then
        assertThat(read("/big")).hasSize(2000);
    }

    @Test
    void thatPagesThatCannotBeUsedShouldResultIntoAReason() {
        // when / then
        assertThatThrownBy(() -> read("/missing")).isInstanceOf(PageUnavailableException.class).hasMessage("The page answered with status 404");
        assertThatThrownBy(() -> read("/pdf")).hasMessage("The page is neither HTML nor text");
        assertThatThrownBy(() -> read("/empty")).hasMessage("The page has no text");
        assertThatThrownBy(() -> read("/loop")).hasMessage("The page redirects too often");
        assertThatThrownBy(() -> read("/nowhere")).hasMessage("The page redirects without a target");
        assertThatThrownBy(() -> read("/nohost")).hasMessage("The address of the page is not allowed");
        assertThatThrownBy(() -> read("/invalid")).hasMessage("The page redirects to an invalid address");
        assertThatThrownBy(() -> read("/cut")).hasMessage("The page could not be read");
    }

    @Test
    void thatAnUnreachableHostAndAnInterruptShouldResultIntoAReason() {
        // given
        when(hostPolicy.allowsScheme(any())).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> reader.read(URI.create("http://127.0.0.1:1/x"))).hasMessage("The page is not reachable");
        Thread.currentThread().interrupt();
        assertThatThrownBy(() -> reader.read(URI.create(base + "/html"))).hasMessage("The page was not read");
        assertThat(Thread.interrupted()).isTrue();
    }

    @Test
    void thatAForbiddenSchemeHostOrCredentialsShouldBeRefusedBeforeAnyRequest() {
        // given
        when(hostPolicy.allowsScheme("http")).thenReturn(false);

        // when / then
        assertThatThrownBy(() -> reader.read(URI.create(base + "/html"))).hasMessage("The address of the page is not allowed");

        // given
        when(hostPolicy.allowsScheme(any())).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> reader.read(URI.create("http://user:pw@127.0.0.1/html"))).hasMessage("The address of the page is not allowed");

        // given
        doThrow(new HostNotAllowedException("The host 127.0.0.1 is not public")).when(hostPolicy).check("127.0.0.1");

        // when / then
        assertThatThrownBy(() -> reader.read(URI.create(base + "/html"))).hasMessage("The host 127.0.0.1 is not public");
    }

    @Test
    void thatOnlyATextThatIsOneLinkShouldBeALink() {
        // when / then
        assertThat(PageReader.linkOf("  https://example.org/a?b=1 ")).contains(URI.create("https://example.org/a?b=1"));
        assertThat(PageReader.linkOf("HTTP://example.org")).isPresent();
        assertThat(PageReader.linkOf("see https://example.org")).isEmpty();
        assertThat(PageReader.linkOf("https://example.org and more")).isEmpty();
        assertThat(PageReader.linkOf("ftp://example.org")).isEmpty();
        assertThat(PageReader.linkOf("https://")).isEmpty();
        assertThat(PageReader.linkOf("https:///path")).isEmpty();
        assertThat(PageReader.linkOf("https://exa mple")).isEmpty();
        assertThat(PageReader.linkOf("http://[bad")).isEmpty();
        assertThat(PageReader.linkOf(" ")).isEmpty();
        assertThat(PageReader.linkOf(null)).isEmpty();
    }
}
