package de.kirchrath.andy.oauthapp.inbound;

import java.security.Principal;
import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.oauthapp.dto.OAuthApplicationDto;
import de.kirchrath.andy.oauthapp.dto.OAuthApplicationListDto;
import de.kirchrath.andy.oauthapp.dto.OAuthApplicationUpdateDto;
import de.kirchrath.andy.oauthapp.dto.OAuthProviderDto;
import de.kirchrath.andy.oauthapp.services.OAuthApplicationApplicationService;
import de.kirchrath.andy.platform.api.TenantMemberships;
import de.kirchrath.andy.platform.api.TenantRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The OAuth applications of a tenant, for its owners only; the tenant in the path is checked by the platform (404). */
@RestController
@RequestMapping("/t/{tenantId}/settings/oauth")
@Tag(name = "OAuth application")
public class OAuthApplicationController {

    private final OAuthApplicationApplicationService applicationService;
    private final TenantMemberships memberships;

    public OAuthApplicationController(OAuthApplicationApplicationService applicationService, TenantMemberships memberships) {
        this.applicationService = applicationService;
        this.memberships = memberships;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listOAuthApplications",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public OAuthApplicationListDto listOAuthApplications(@PathVariable UUID tenantId,
            @Parameter(hidden = true) Principal principal) {
        return applicationService.list(role(principal, tenantId));
    }

    @PutMapping(path = "/{provider}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "saveOAuthApplication",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public OAuthApplicationDto saveOAuthApplication(@PathVariable UUID tenantId, @PathVariable OAuthProviderDto provider,
            @Valid @RequestBody OAuthApplicationUpdateDto update, @Parameter(hidden = true) Principal principal) {
        return applicationService.save(provider, update, role(principal, tenantId));
    }

    @DeleteMapping("/{provider}")
    @Operation(
            operationId = "deleteOAuthApplication",
            responses = {
                @ApiResponse(responseCode = "204"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void deleteOAuthApplication(@PathVariable UUID tenantId, @PathVariable OAuthProviderDto provider,
            @Parameter(hidden = true) Principal principal) {
        applicationService.delete(provider, role(principal, tenantId));
    }

    private TenantRole role(Principal principal, UUID tenantId) {
        return memberships.roleIn(principal, tenantId).orElseThrow();
    }
}
