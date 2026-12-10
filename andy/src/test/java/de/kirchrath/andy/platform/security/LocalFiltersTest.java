package de.kirchrath.andy.platform.security;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class LocalFiltersTest {

    private static int statusOf(LocalHostFilter filter, String host, String origin) throws Exception {
        var request = new MockHttpServletRequest();
        request.setServerName(host);
        if (origin != null) {
            request.addHeader("Origin", origin);
        }
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }

    @Test
    void givenAllowedOriginList_whenOriginIsListed_thenPasses() throws Exception {
        var filter = new LocalHostFilter(List.of("https://andy.example"));
        assertThat(statusOf(filter, "localhost", "https://andy.example")).isEqualTo(200);
    }

    @Test
    void givenIpv6Loopback_whenOriginIsLoopback_thenPasses() throws Exception {
        var filter = new LocalHostFilter(List.of());
        assertThat(statusOf(filter, "[::1]", "https://127.0.0.1:8443")).isEqualTo(200);
    }

    @Test
    void givenUnparsableOrigin_whenChecked_thenForbidden() throws Exception {
        assertThat(statusOf(new LocalHostFilter(List.of()), "localhost", "http://[bad")).isEqualTo(403);
    }

    @Test
    void givenOriginWithoutHost_whenChecked_thenForbidden() throws Exception {
        assertThat(statusOf(new LocalHostFilter(List.of()), "localhost", "http:///x")).isEqualTo(403);
    }

    @Test
    void givenOriginWithOtherScheme_whenChecked_thenForbidden() throws Exception {
        assertThat(statusOf(new LocalHostFilter(List.of()), "localhost", "file://localhost")).isEqualTo(403);
    }

    @Test
    void givenNoWebSocketEndpoint_whenQueryParameterIsSent_thenItIsNotAccepted() throws Exception {
        var filter = new LocalTokenFilter(new LocalToken("t"), "");
        var request = new MockHttpServletRequest();
        request.setServletPath("");
        request.setParameter("access_token", "t");
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication())
                .isNull();
    }

    @Test
    void givenANonBearerAuthorizationHeader_whenFiltering_thenNobodyIsLoggedIn() throws Exception {
        var filter = new LocalTokenFilter(new LocalToken("t"), "/ws");
        var request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Basic dDp0");
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication())
                .isNull();
    }

    @Test
    void givenToken_whenMatching_thenNullAndWrongAreRejected() {
        var token = new LocalToken("t");
        assertThat(token.matches("t")).isTrue();
        assertThat(token.matches("x")).isFalse();
        assertThat(token.matches(null)).isFalse();
    }
}
