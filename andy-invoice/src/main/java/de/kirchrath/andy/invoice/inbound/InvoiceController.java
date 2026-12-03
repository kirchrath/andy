package de.kirchrath.andy.invoice.inbound;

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

import de.kirchrath.andy.invoice.dto.LifeAreaDto;
import de.kirchrath.andy.invoice.dto.InvoiceDto;
import de.kirchrath.andy.invoice.dto.InvoiceListDto;
import de.kirchrath.andy.invoice.dto.InvoiceStatusDto;
import de.kirchrath.andy.invoice.dto.InvoiceUpdateDto;
import de.kirchrath.andy.invoice.services.InvoiceApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/invoices")
@Tag(name = "Invoices")
public class InvoiceController {


    private static final String ID = "/{id}";
    private static final String AREA = "area";
    private static final String PROJECT = "project";
    private static final String TAG = "tag";

    private final InvoiceApplicationService invoiceApplicationService;

    public InvoiceController(InvoiceApplicationService invoiceApplicationService) {
        this.invoiceApplicationService = invoiceApplicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listInvoices",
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
    public InvoiceListDto listInvoices(
            @RequestParam(required = false) InvoiceStatusDto status,
            @RequestParam(name = AREA, required = false, defaultValue = "") List<LifeAreaDto> areas,
            @RequestParam(name = PROJECT, required = false) UUID project,
            @RequestParam(name = TAG, required = false) String tag,
            @Parameter(hidden = true) Pageable pageable) {
        return invoiceApplicationService.listInvoices(status, areas, project, tag, pageable);
    }

    @GetMapping(path = "/due", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listInvoicesDueInRange",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public InvoiceListDto listInvoicesDueInRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
            @RequestParam(name = AREA, required = false, defaultValue = "") List<LifeAreaDto> areas,
            @RequestParam(name = PROJECT, required = false) UUID project) {
        return invoiceApplicationService.listInvoicesDueInRange(from, to, areas, project);
    }

    @GetMapping(path = "/tags", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listInvoiceTags",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content)
            })
    public List<String> listInvoiceTags(@RequestParam(name = AREA, required = false, defaultValue = "") List<LifeAreaDto> areas) {
        return invoiceApplicationService.listTags(areas);
    }

    @GetMapping(path = ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getInvoice",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public InvoiceDto getInvoice(@PathVariable UUID id) {
        return invoiceApplicationService.getInvoice(id);
    }

    @PutMapping(path = ID, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "updateInvoice",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public InvoiceDto updateInvoice(@PathVariable UUID id, @Valid @RequestBody InvoiceUpdateDto update) {
        return invoiceApplicationService.updateInvoice(id, update);
    }

    @PostMapping(path = ID + "/pay", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "payInvoice",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public InvoiceDto payInvoice(@PathVariable UUID id) {
        return invoiceApplicationService.payInvoice(id);
    }

    @PostMapping(path = ID + "/cancel", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "cancelInvoice",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public InvoiceDto cancelInvoice(@PathVariable UUID id) {
        return invoiceApplicationService.cancelInvoice(id);
    }

    @PostMapping(path = ID + "/reopen", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "reopenInvoice",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public InvoiceDto reopenInvoice(@PathVariable UUID id) {
        return invoiceApplicationService.reopenInvoice(id);
    }
}
