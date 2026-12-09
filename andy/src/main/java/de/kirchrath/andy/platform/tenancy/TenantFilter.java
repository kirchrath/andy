package de.kirchrath.andy.platform.tenancy;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

import de.kirchrath.andy.platform.api.ActiveTenants;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantMemberships;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Every request with data names its tenant in the path ({@code /t/{tenantId}/…}); the request then runs in the context of
 * that tenant. A missing or invalid tenant, a tenant the user is no member of and an unknown or locked tenant all answer
 * {@code 404}, so the answer does not tell whether a tenant exists. Only the given paths (open paths, WebSocket endpoint, the list of the tenants)
 * work without a tenant.
 */
public class TenantFilter extends OncePerRequestFilter {

    private static final Pattern TENANT_PATH = Pattern.compile("^/t/([^/]+)(/.*)?$");

    private final List<String> withoutTenant;
    private final TenantMemberships memberships;
    private final ActiveTenants activeTenants;
    private final TenantContext context;
    private final AntPathMatcher matcher = new AntPathMatcher();
    private final UrlPathHelper pathHelper = new UrlPathHelper();

    public TenantFilter(List<String> withoutTenant, TenantMemberships memberships, ActiveTenants activeTenants,
            TenantContext context) {
        this.withoutTenant = withoutTenant;
        this.memberships = memberships;
        this.activeTenants = activeTenants;
        this.context = context;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var path = pathHelper.getPathWithinApplication(request);
        if (withoutTenant.stream().anyMatch(pattern -> matcher.match(pattern, path))) {
            chain.doFilter(request, response);
            return;
        }
        var tenantId = tenantId(path).filter(id -> isMember(request, id) && activeTenants.isActive(id));
        if (tenantId.isEmpty()) {
            response.sendError(HttpStatus.NOT_FOUND.value());
            return;
        }
        try (var ignored = context.enterTenant(tenantId.get())) {
            chain.doFilter(request, response);
        }
    }

    private boolean isMember(HttpServletRequest request, UUID tenantId) {
        var principal = request.getUserPrincipal();
        return principal != null && memberships.roleIn(principal, tenantId).isPresent();
    }

    private Optional<UUID> tenantId(String path) {
        var matched = TENANT_PATH.matcher(path);
        if (!matched.matches()) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(matched.group(1)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
