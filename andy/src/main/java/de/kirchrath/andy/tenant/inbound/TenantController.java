package de.kirchrath.andy.tenant.inbound;

import java.security.Principal;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.platform.api.ServerEdition;
import de.kirchrath.andy.platform.api.TenantMemberships;
import de.kirchrath.andy.tenant.services.TenantApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Requests of the members on their tenant; the tenant in the path is checked by the platform (not a member: 404). Only
 * in the server edition, since andy-admin decides about the deletion.
 */
@ServerEdition
@RestController
@Tag(name = "Tenants")
public class TenantController {

    private final TenantApplicationService tenantApplicationService;
    private final TenantMemberships memberships;

    public TenantController(TenantApplicationService tenantApplicationService, TenantMemberships memberships) {
        this.tenantApplicationService = tenantApplicationService;
        this.memberships = memberships;
    }

    @PostMapping("/t/{tenantId}/deletion-request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(
            operationId = "requestTenantDeletion",
            responses = {
                @ApiResponse(responseCode = "202"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public void requestTenantDeletion(@PathVariable UUID tenantId, @Parameter(hidden = true) Principal principal) {
        tenantApplicationService.requestDeletion(tenantId, memberships.roleIn(principal, tenantId).orElseThrow());
    }
}
