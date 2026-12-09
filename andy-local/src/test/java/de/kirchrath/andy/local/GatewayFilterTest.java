package de.kirchrath.andy.local;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class GatewayFilterTest {

    @TempDir
    Path frontend;

    private final HttpProxy proxy = new HttpProxy(new ServicePorts(Map.of()));

    @BeforeEach
    void createFrontend() throws Exception {
        Files.writeString(frontend.resolve("index.html"), "<html>index</html>");
        Files.writeString(frontend.resolve("app.js"), "console.log(1)");
        Files.writeString(frontend.resolve("LICENSE"), "licence");
    }

    private MockHttpServletResponse call(GatewayFilter filter, String uri, String host, String upgrade, MockFilterChain chain)
            throws Exception {
        var request = new MockHttpServletRequest("GET", uri);
        request.setRequestURI(uri);
        request.setServerName(host);
        if (upgrade != null) {
            request.addHeader("Upgrade", upgrade);
        }
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }

    @Test
    void thatAFileOfTheUserInterfaceShouldBeServedWithItsType() throws Exception {
        // given
        var filter = new GatewayFilter(proxy, frontend.toString());

        // when
        var response = call(filter, "/app.js", "localhost", null, new MockFilterChain());

        // then
        assertThat(response.getContentAsString()).isEqualTo("console.log(1)");
        assertThat(response.getContentType()).contains("javascript");
    }

    @Test
    void thatAFileWithoutKnownTypeShouldBeServedAsBytes() throws Exception {
        // given
        var filter = new GatewayFilter(proxy, frontend.toString());

        // when
        var response = call(filter, "/LICENSE", "localhost", null, new MockFilterChain());

        // then
        assertThat(response.getContentType()).isEqualTo("application/octet-stream");
    }

    @Test
    void thatARouteOfTheSinglePageAndAPathOutsideShouldResultIntoTheIndex() throws Exception {
        // given
        var filter = new GatewayFilter(proxy, frontend.toString());

        // when
        var route = call(filter, "/tasks/12", "localhost", null, new MockFilterChain());
        var outside = call(filter, "/../secret.txt", "localhost", null, new MockFilterChain());

        // then
        assertThat(route.getContentAsString()).isEqualTo("<html>index</html>");
        assertThat(outside.getContentAsString()).isEqualTo("<html>index</html>");
    }

    @Test
    void thatWithoutUserInterfaceThePageShouldNotBeFound() throws Exception {
        // when / then
        assertThat(call(new GatewayFilter(proxy, ""), "/", "localhost", null, new MockFilterChain()).getStatus())
                .isEqualTo(404);
        assertThat(call(new GatewayFilter(proxy, null), "/", "localhost", null, new MockFilterChain()).getStatus())
                .isEqualTo(404);
    }

    @Test
    void thatAForeignHostShouldBeForbiddenAndAWebSocketHandshakeShouldPassOn() throws Exception {
        // given
        var filter = new GatewayFilter(proxy, frontend.toString());
        var chain = new MockFilterChain();

        // when
        var foreign = call(filter, "/", "evil.example", null, new MockFilterChain());
        call(filter, "/api/andy-task/ws", "localhost", "WebSocket", chain);

        // then
        assertThat(foreign.getStatus()).isEqualTo(403);
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void thatAnUnknownServiceShouldNotBeFound() throws Exception {
        // given
        var filter = new GatewayFilter(proxy, frontend.toString());

        // when
        var unknown = call(filter, "/api/andy-nope/x", "localhost", null, new MockFilterChain());
        var withoutPath = call(filter, "/api/andy-nope", "localhost", null, new MockFilterChain());

        // then
        assertThat(unknown.getStatus()).isEqualTo(404);
        assertThat(withoutPath.getStatus()).isEqualTo(404);
    }

    @Test
    void thatThePathOfAndyShouldBeForwardedAndAnotherPathBelowApiShouldResultIntoTheIndex() throws Exception {
        // given
        var filter = new GatewayFilter(proxy, frontend.toString());

        // when
        var andy = call(filter, "/api/andy/t/x/tasks", "localhost", null, new MockFilterChain());
        var other = call(filter, "/api/other", "localhost", null, new MockFilterChain());

        // then
        assertThat(andy.getStatus()).isEqualTo(404);
        assertThat(other.getContentAsString()).isEqualTo("<html>index</html>");
    }
}
