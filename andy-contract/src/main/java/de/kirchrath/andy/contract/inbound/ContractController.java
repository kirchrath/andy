package de.kirchrath.andy.contract.inbound;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.contract.dto.LifeAreaDto;
import de.kirchrath.andy.contract.dto.ContractDto;
import de.kirchrath.andy.contract.dto.ContractListDto;
import de.kirchrath.andy.contract.dto.ContractStatusDto;
import de.kirchrath.andy.contract.dto.ContractUpdateDto;
import de.kirchrath.andy.contract.services.ContractApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/contracts")
@Tag(name = "Contracts")
public class ContractController {


    private static final String ID = "/{id}";
    private static final String AREA = "area";
    private static final String PROJECT = "project";
    private static final String TAG = "tag";

    private final ContractApplicationService contractApplicationService;

    public ContractController(ContractApplicationService contractApplicationService) {
        this.contractApplicationService = contractApplicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listContracts",
            parameters = {
                @Parameter(name = "page", in = ParameterIn.QUERY,
                        schema = @Schema(type = "integer", minimum = "0", defaultValue = "0")),
                @Parameter(name = "size", in = ParameterIn.QUERY, schema = @Schema(type = "integer", minimum = "1"))
            },
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public ContractListDto listContracts(
            @RequestParam(required = false) ContractStatusDto status,
            @RequestParam(name = AREA, required = false, defaultValue = "") List<LifeAreaDto> areas,
            @RequestParam(name = PROJECT, required = false) UUID project,
            @RequestParam(name = TAG, required = false) String tag,
            @Parameter(hidden = true) Pageable pageable) {
        return contractApplicationService.listContracts(status, areas, project, tag, pageable);
    }

    @GetMapping(path = "/deadlines", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listContractsWithDeadlineInRange",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public ContractListDto listContractsWithDeadlineInRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
            @RequestParam(name = AREA, required = false, defaultValue = "") List<LifeAreaDto> areas,
            @RequestParam(name = PROJECT, required = false) UUID project) {
        return contractApplicationService.listContractsWithDeadlineInRange(from, to, areas, project);
    }

    @GetMapping(path = "/tags", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listContractTags",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public List<String> listContractTags(@RequestParam(name = AREA, required = false, defaultValue = "") List<LifeAreaDto> areas) {
        return contractApplicationService.listTags(areas);
    }

    @GetMapping(path = ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getContract",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ContractDto getContract(@PathVariable UUID id) {
        return contractApplicationService.getContract(id);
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
    public ContractDto updateContract(@PathVariable UUID id, @Valid @RequestBody ContractUpdateDto update) {
        return contractApplicationService.updateContract(id, update);
    }

    @PostMapping(path = ID + "/end", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "endContract",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ContractDto endContract(@PathVariable UUID id) {
        return contractApplicationService.endContract(id);
    }

    @PostMapping(path = ID + "/cancel", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "cancelContract",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ContractDto cancelContract(@PathVariable UUID id) {
        return contractApplicationService.cancelContract(id);
    }

    @PostMapping(path = ID + "/reactivate", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "reactivateContract",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ContractDto reactivateContract(@PathVariable UUID id) {
        return contractApplicationService.reactivateContract(id);
    }
}
