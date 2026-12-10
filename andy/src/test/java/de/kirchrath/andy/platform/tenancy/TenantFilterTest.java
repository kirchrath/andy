package de.kirchrath.andy.platform.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.Principal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import de.kirchrath.andy.platform.api.TenantAvailability;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantRole;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

class TenantFilterTest {

    private static final UUID MEMBER_OF = UUID.randomUUID();
    private static final UUID LOCKED = UUID.randomUUID();
    private static final Principal USER = () -> "user";

    private final TenantContext context = new TenantContext("andy");
    private final AtomicReference<Optional<UUID>> seen = new AtomicReference<>();
    private final TenantFilter filter = new TenantFilter(List.of("/actuator/health", "/v3/api-docs/**"),
            (principal, tenantId) -> tenantId.equals(MEMBER_OF) || tenantId.equals(LOCKED)
                    ? Optional.of(TenantRole.MEMBER) : Optional.empty(),
            tenantId -> tenantId.equals(LOCKED) ? TenantAvailability.LOCKED : TenantAvailability.ACTIVE,
            context);

    @Test
    void thatARequestForAnActiveTenantOfTheUserShouldResultIntoItsContext() throws Exception {
        // given
        var request = request("/t/" + MEMBER_OF + "/tasks", USER);

        // when
        var response = filter(request);

        // then
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(seen.get()).contains(MEMBER_OF);
        assertThat(context.tenantId()).isEmpty();
    }

    @Test
    void thatARequestToTheTenantItselfShouldResultIntoItsContext() throws Exception {
        // given / when / then
        assertThat(filter(request("/t/" + MEMBER_OF, USER)).getStatus()).isEqualTo(200);
    }

    @Test
    void thatAnOpenPathShouldResultIntoNoContext() throws Exception {
        // given / when
        var response = filter(request("/v3/api-docs/swagger-config", null));

        // then
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(seen.get()).isEmpty();
    }

    @Test
    void thatRequestsWithoutAUsableTenantShouldResultIntoNotFound() throws Exception {
        // given
        var paths = List.of("/tasks", "/t/not-a-uuid/tasks", "/t/" + UUID.randomUUID() + "/tasks",
                "/t/" + LOCKED + "/tasks", "/x/t/" + MEMBER_OF + "/tasks");

        // when / then
        for (var path : paths) {
            assertThat(filter(request(path, USER)).getStatus()).as(path).isEqualTo(404);
        }
        assertThat(filter(request("/t/" + MEMBER_OF + "/tasks", null)).getStatus()).isEqualTo(404);
        assertThat(seen.get()).isNull();
    }

    private static MockHttpServletRequest request(String path, Principal principal) {
        var request = new MockHttpServletRequest("GET", path);
        request.setUserPrincipal(principal);
        return request;
    }

    private MockHttpServletResponse filter(MockHttpServletRequest request) throws Exception {
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain(new HttpServlet() {
            @Override
            protected void service(HttpServletRequest req, HttpServletResponse res) {
                seen.set(context.tenantId());
            }
        }));
        return response;
    }
}
