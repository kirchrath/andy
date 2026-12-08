package de.kirchrath.andy.source.inbound;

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
import de.kirchrath.andy.source.dto.SourceConnectDto;
import de.kirchrath.andy.source.dto.SourceCreateDto;
import de.kirchrath.andy.source.dto.SourceDto;
import de.kirchrath.andy.source.dto.SourceListDto;
import de.kirchrath.andy.source.dto.SourceTestResultDto;
import de.kirchrath.andy.source.dto.SourceUpdateDto;
import de.kirchrath.andy.source.services.SourceApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The sources of the signed-in member; the tenant in the path is checked by the platform (not a member: 404). */
@RestController
@RequestMapping("/t/{tenantId}/sources")
@Tag(name = "Sources")
public class SourceController {

    private static final String ID = "/{id}";

    private final SourceApplicationService applicationService;

    public SourceController(SourceApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listSources",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public SourceListDto listSources(@PathVariable UUID tenantId) {
        return applicationService.listSources();
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createSource",
            responses = {
                @ApiResponse(responseCode = "201"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ResourceReferenceDto createSource(@PathVariable UUID tenantId, @Valid @RequestBody SourceCreateDto create) {
        return applicationService.createSource(create);
    }

    @GetMapping(path = ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getSource",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public SourceDto getSource(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.getSource(id);
    }

    @PutMapping(path = ID, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "updateSource",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public SourceDto updateSource(@PathVariable UUID tenantId, @PathVariable UUID id,
            @Valid @RequestBody SourceUpdateDto update) {
        return applicationService.updateSource(id, update);
    }

    @PostMapping(path = ID + "/test", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "testSource",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public SourceTestResultDto testSource(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.testSource(id);
    }

    @PostMapping(path = ID + "/connect", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "connectSource",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public SourceConnectDto connectSource(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.connectSource(id);
    }

    @DeleteMapping(ID)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteSource",
            responses = {
                @ApiResponse(responseCode = "204"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public void deleteSource(@PathVariable UUID tenantId, @PathVariable UUID id) {
        applicationService.deleteSource(id);
    }
}
