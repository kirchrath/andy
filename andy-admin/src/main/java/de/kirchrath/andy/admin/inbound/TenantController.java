package de.kirchrath.andy.admin.inbound;

import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.admin.dto.ResourceReferenceDto;
import de.kirchrath.andy.admin.dto.TenantCreateDto;
import de.kirchrath.andy.admin.dto.TenantDto;
import de.kirchrath.andy.admin.dto.TenantListDto;
import de.kirchrath.andy.admin.dto.TenantUpdateDto;
import de.kirchrath.andy.admin.services.TenantApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/tenants")
@Tag(name = "Tenants")
public class TenantController {

    private static final String ID = "/{id}";

    private final TenantApplicationService tenantApplicationService;

    public TenantController(TenantApplicationService tenantApplicationService) {
        this.tenantApplicationService = tenantApplicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listTenants",
            parameters = {
                @Parameter(name = "page", in = ParameterIn.QUERY,
                        schema = @Schema(type = "integer", minimum = "0", defaultValue = "0")),
                @Parameter(name = "size", in = ParameterIn.QUERY, schema = @Schema(type = "integer", minimum = "1"))
            },
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content)
            })
    public TenantListDto listTenants(@Parameter(hidden = true) Pageable pageable) {
        return tenantApplicationService.listTenants(pageable);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createTenant",
            responses = {
                @ApiResponse(responseCode = "201"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content)
            })
    public ResourceReferenceDto createTenant(@Valid @RequestBody TenantCreateDto create) {
        return tenantApplicationService.createTenant(create);
    }

    @GetMapping(path = ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getTenant",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public TenantDto getTenant(@PathVariable UUID id) {
        return tenantApplicationService.getTenant(id);
    }

    @PutMapping(path = ID, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "updateTenant",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public TenantDto updateTenant(@PathVariable UUID id, @Valid @RequestBody TenantUpdateDto update) {
        return tenantApplicationService.updateTenant(id, update);
    }

    @PostMapping(path = ID + "/lock", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "lockTenant",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public TenantDto lockTenant(@PathVariable UUID id) {
        return tenantApplicationService.lockTenant(id);
    }

    @PostMapping(path = ID + "/unlock", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "unlockTenant",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public TenantDto unlockTenant(@PathVariable UUID id) {
        return tenantApplicationService.unlockTenant(id);
    }

    @PostMapping(path = ID + "/request-deletion", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "requestTenantDeletion",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public TenantDto requestTenantDeletion(@PathVariable UUID id) {
        return tenantApplicationService.requestDeletion(id);
    }

    @PostMapping(path = ID + "/delete-now", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "deleteTenantNow",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public TenantDto deleteTenantNow(@PathVariable UUID id) {
        return tenantApplicationService.deleteNow(id);
    }

    @PostMapping(path = ID + "/retry", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "retryTenantProvisioning",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "403", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public TenantDto retryTenantProvisioning(@PathVariable UUID id) {
        return tenantApplicationService.retryProvisioning(id);
    }
}
