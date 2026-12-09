package de.kirchrath.andy.tenant.inbound;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.platform.api.LocalEdition;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.dto.TenantListItemDto;
import de.kirchrath.andy.tenant.dto.TenantNameDto;
import de.kirchrath.andy.tenant.dto.TenantRoleDto;
import de.kirchrath.andy.tenant.services.TenantApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Creates, renames and deletes tenants in the tenant switcher of the local edition; there is no andy-admin, and the one
 * local user owns every tenant.
 */
@LocalEdition
@RestController
@Tag(name = "Tenants")
public class LocalTenantController {

    private final TenantApplicationService tenantApplicationService;
    private final TenantContext context;

    public LocalTenantController(TenantApplicationService tenantApplicationService, TenantContext context) {
        this.tenantApplicationService = tenantApplicationService;
        this.context = context;
    }

    @PostMapping("/tenants")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createTenant",
            responses = {
                @ApiResponse(responseCode = "201"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public TenantListItemDto createTenant(@Valid @RequestBody TenantNameDto request) {
        var id = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.createLocal(id, request.name()));
        return new TenantListItemDto(id, request.name(), TenantRoleDto.OWNER);
    }

    @PutMapping("/tenants/{id}")
    @Operation(
            operationId = "renameTenant",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public TenantListItemDto renameTenant(@PathVariable UUID id, @Valid @RequestBody TenantNameDto request) {
        context.runGlobal(() -> tenantApplicationService.rename(id, request.name()));
        return new TenantListItemDto(id, request.name(), TenantRoleDto.OWNER);
    }

    @DeleteMapping("/tenants/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteTenant",
            responses = {
                @ApiResponse(responseCode = "204"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public void deleteTenant(@PathVariable UUID id) {
        context.runGlobal(() -> tenantApplicationService.deleteUnlessLast(id));
    }
}
