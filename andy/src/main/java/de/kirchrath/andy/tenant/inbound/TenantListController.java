package de.kirchrath.andy.tenant.inbound;

import java.security.Principal;
import java.util.Comparator;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantMemberships;
import de.kirchrath.andy.tenant.dto.TenantListItemDto;
import de.kirchrath.andy.tenant.dto.TenantRoleDto;
import de.kirchrath.andy.tenant.services.TenantApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/** The tenants the signed-in user is a member of (and that are not locked), by name; the frontend offers them to switch between. */
@RestController
@Tag(name = "Tenants")
public class TenantListController {

    private final TenantApplicationService tenantApplicationService;
    private final TenantMemberships memberships;
    private final TenantContext context;

    public TenantListController(TenantApplicationService tenantApplicationService, TenantMemberships memberships,
            TenantContext context) {
        this.context = context;
        this.tenantApplicationService = tenantApplicationService;
        this.memberships = memberships;
    }

    @GetMapping(path = "/tenants", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listTenants",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public List<TenantListItemDto> listTenants(@Parameter(hidden = true) Principal principal) {
        return context.callGlobal(tenantApplicationService::activeTenants).stream()
                .flatMap(tenant -> memberships.roleIn(principal, tenant.id()).stream()
                        .map(role -> new TenantListItemDto(tenant.id(), tenant.name(), TenantRoleDto.valueOf(role.name()))))
                .sorted(Comparator.comparing(item -> item.name().toLowerCase()))
                .toList();
    }
}
