package de.kirchrath.andy.target.inbound;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.target.dto.TargetConnectDto;
import de.kirchrath.andy.target.dto.TargetCreateDto;
import de.kirchrath.andy.target.dto.TargetDto;
import de.kirchrath.andy.target.dto.TargetListDto;
import de.kirchrath.andy.target.dto.TargetTestResultDto;
import de.kirchrath.andy.target.dto.TargetUpdateDto;
import de.kirchrath.andy.target.services.TargetApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The targets of the signed-in member; the tenant in the path is checked by the platform (not a member: 404). */
@RestController
@RequestMapping("/t/{tenantId}/targets")
@Tag(name = "Targets")
public class TargetController {

    private static final String ID = "/{id}";

    private final TargetApplicationService applicationService;

    public TargetController(TargetApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listTargets",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public TargetListDto listTargets(@PathVariable UUID tenantId) {
        return applicationService.listTargets();
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createTarget",
            responses = {
                @ApiResponse(responseCode = "201"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ResourceReferenceDto createTarget(@PathVariable UUID tenantId, @Valid @RequestBody TargetCreateDto create) {
        return applicationService.createTarget(create);
    }

    @GetMapping(path = ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getTarget",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public TargetDto getTarget(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.getTarget(id);
    }

    @PutMapping(path = ID, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "updateTarget",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public TargetDto updateTarget(@PathVariable UUID tenantId, @PathVariable UUID id,
            @Valid @RequestBody TargetUpdateDto update) {
        return applicationService.updateTarget(id, update);
    }

    @PostMapping(path = ID + "/test", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "testTarget",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public TargetTestResultDto testTarget(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.testTarget(id);
    }

    @PostMapping(path = ID + "/connect", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "connectTarget",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public TargetConnectDto connectTarget(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.connectTarget(id);
    }

    @DeleteMapping(ID)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteTarget",
            responses = {
                @ApiResponse(responseCode = "204"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public void deleteTarget(@PathVariable UUID tenantId, @PathVariable UUID id) {
        applicationService.deleteTarget(id);
    }
}
