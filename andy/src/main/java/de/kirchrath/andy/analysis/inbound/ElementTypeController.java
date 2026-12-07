package de.kirchrath.andy.analysis.inbound;

import java.security.Principal;
import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.analysis.dto.ElementTypeDto;
import de.kirchrath.andy.analysis.dto.ElementTypeSettingDto;
import de.kirchrath.andy.analysis.dto.ElementTypeSettingListDto;
import de.kirchrath.andy.analysis.dto.ElementTypeUpdateDto;
import de.kirchrath.andy.analysis.services.ElementTypeApplicationService;
import de.kirchrath.andy.platform.api.TenantMemberships;
import de.kirchrath.andy.platform.api.TenantRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The element types the analysis looks for, for the owners of a tenant only; the tenant in the path is checked (404). */
@RestController
@RequestMapping("/t/{tenantId}/settings/element-types")
@Tag(name = "Element types")
public class ElementTypeController {

    private final ElementTypeApplicationService applicationService;
    private final TenantMemberships memberships;

    public ElementTypeController(ElementTypeApplicationService applicationService, TenantMemberships memberships) {
        this.applicationService = applicationService;
        this.memberships = memberships;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listElementTypes",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ElementTypeSettingListDto listElementTypes(@PathVariable UUID tenantId,
            @Parameter(hidden = true) Principal principal) {
        return applicationService.list(role(principal, tenantId));
    }

    @PutMapping(path = "/{type}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "setElementType",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ElementTypeSettingDto setElementType(@PathVariable UUID tenantId, @PathVariable ElementTypeDto type,
            @Valid @RequestBody ElementTypeUpdateDto update, @Parameter(hidden = true) Principal principal) {
        return applicationService.set(type, update.active(), role(principal, tenantId));
    }

    private TenantRole role(Principal principal, UUID tenantId) {
        return memberships.roleIn(principal, tenantId).orElseThrow();
    }
}
