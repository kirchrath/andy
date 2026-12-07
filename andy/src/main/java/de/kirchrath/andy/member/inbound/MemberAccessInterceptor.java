package de.kirchrath.andy.member.inbound;

import java.util.UUID;

import org.springframework.dao.DataAccessException;
import org.springframework.data.relational.core.conversion.DbActionExecutionException;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import de.kirchrath.andy.member.dto.MemberAccessDto;
import de.kirchrath.andy.member.services.MemberApplicationService;
import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantMemberships;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * Enters every member that accesses a tenant into its member list, with the data of the token (so also the first owner,
 * whom andy-admin adds in Keycloak), and makes an invited member active. Requests without a tenant are left alone.
 */
@Slf4j
@ServerEdition
@Component
public class MemberAccessInterceptor implements HandlerInterceptor {

    private final MemberApplicationService memberApplicationService;
    private final TenantMemberships memberships;
    private final TenantContext context;

    public MemberAccessInterceptor(MemberApplicationService memberApplicationService, TenantMemberships memberships,
            TenantContext context) {
        this.memberApplicationService = memberApplicationService;
        this.memberships = memberships;
        this.context = context;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var tenantId = context.tenantId();
        if (tenantId.isPresent() && request.getUserPrincipal() instanceof JwtAuthenticationToken token) {
            var jwt = token.getToken();
            var access = new MemberAccessDto(UUID.fromString(jwt.getSubject()),
                    jwt.getClaimAsString(StandardClaimNames.EMAIL),
                    jwt.getClaimAsString(StandardClaimNames.GIVEN_NAME),
                    jwt.getClaimAsString(StandardClaimNames.FAMILY_NAME),
                    memberships.roleIn(token, tenantId.get()).orElseThrow());
            try {
                memberApplicationService.registerAccess(access);
            } catch (DataAccessException | DbActionExecutionException e) {
                // The first requests of a member often come in parallel; one of them enters the member, the others fail.
                log.debug("Member {} of tenant {} was entered by a parallel request", access.id(), tenantId.get(), e);
            }
        }
        return true;
    }
}
