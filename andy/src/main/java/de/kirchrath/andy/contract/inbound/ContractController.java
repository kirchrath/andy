package de.kirchrath.andy.contract.inbound;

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

import de.kirchrath.andy.contract.dto.ContractContentDto;
import de.kirchrath.andy.contract.dto.ContractDto;
import de.kirchrath.andy.contract.dto.ContractListDto;
import de.kirchrath.andy.contract.dto.ContractTerminateDto;
import de.kirchrath.andy.contract.dto.ContractUpdateDto;
import de.kirchrath.andy.contract.services.ContractApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The contracts of a tenant; every member may change them. The tenant in the path is checked by the platform (not a member: 404). */
@RestController
@RequestMapping("/t/{tenantId}/contracts")
@Tag(name = "Contracts")
public class ContractController {

    private static final String ID = "/{id}";

    private final ContractApplicationService applicationService;

    public ContractController(ContractApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listContracts",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ContractListDto listContracts(@PathVariable UUID tenantId) {
        return applicationService.listContracts();
    }

    @GetMapping(path = ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getContract",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ContractDto getContract(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.getContract(id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createContract",
            responses = {
                @ApiResponse(responseCode = "201"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ContractDto createContract(@PathVariable UUID tenantId, @Valid @RequestBody ContractContentDto content) {
        return applicationService.createContract(content);
    }

    @PutMapping(path = ID, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "updateContract",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ContractDto updateContract(@PathVariable UUID tenantId, @PathVariable UUID id,
            @Valid @RequestBody ContractUpdateDto update) {
        return applicationService.updateContract(id, update);
    }

    @PostMapping(path = ID + "/terminate", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "terminateContract",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ContractDto terminateContract(@PathVariable UUID tenantId, @PathVariable UUID id,
            @Valid @RequestBody ContractTerminateDto terminate) {
        return applicationService.terminateContract(id, terminate.endDate());
    }

    @PostMapping(path = ID + "/reactivate", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "reactivateContract",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ContractDto reactivateContract(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.reactivateContract(id);
    }

    @DeleteMapping(ID)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteContract",
            responses = {
                @ApiResponse(responseCode = "204", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public void deleteContract(@PathVariable UUID tenantId, @PathVariable UUID id) {
        applicationService.deleteContract(id);
    }
}
