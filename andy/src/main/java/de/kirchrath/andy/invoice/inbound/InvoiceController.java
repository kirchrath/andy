package de.kirchrath.andy.invoice.inbound;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.invoice.api.InvoiceStatusDto;
import de.kirchrath.andy.invoice.dto.InvoiceContentDto;
import de.kirchrath.andy.invoice.dto.InvoiceDto;
import de.kirchrath.andy.invoice.dto.InvoiceListDto;
import de.kirchrath.andy.invoice.dto.InvoiceUpdateDto;
import de.kirchrath.andy.invoice.services.InvoiceApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The invoices of a tenant; every member may change them (a contract that does not exist: 400). The tenant in the path is checked by the platform (not a member: 404). */
@RestController
@RequestMapping("/t/{tenantId}/invoices")
@Tag(name = "Invoices")
public class InvoiceController {

    private static final String ID = "/{id}";

    private final InvoiceApplicationService applicationService;

    public InvoiceController(InvoiceApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listInvoices",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public InvoiceListDto listInvoices(@PathVariable UUID tenantId, @RequestParam(required = false) InvoiceStatusDto status,
            @RequestParam(required = false) UUID contractId) {
        return applicationService.listInvoices(status, contractId);
    }

    @GetMapping(path = ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getInvoice",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public InvoiceDto getInvoice(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.getInvoice(id);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createInvoice",
            responses = {
                @ApiResponse(responseCode = "201"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public InvoiceDto createInvoice(@PathVariable UUID tenantId, @Valid @RequestBody InvoiceContentDto content) {
        return applicationService.createInvoice(content);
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
    public InvoiceDto updateInvoice(@PathVariable UUID tenantId, @PathVariable UUID id,
            @Valid @RequestBody InvoiceUpdateDto update) {
        return applicationService.updateInvoice(id, update);
    }

    @PostMapping(path = ID + "/pay", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "payInvoice",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public InvoiceDto payInvoice(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.payInvoice(id);
    }

    @PostMapping(path = ID + "/reopen", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "reopenInvoice",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public InvoiceDto reopenInvoice(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.reopenInvoice(id);
    }

    @PostMapping(path = ID + "/cancel", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "cancelInvoice",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public InvoiceDto cancelInvoice(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.cancelInvoice(id);
    }

    @DeleteMapping(ID)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteInvoice",
            responses = {
                @ApiResponse(responseCode = "204", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public void deleteInvoice(@PathVariable UUID tenantId, @PathVariable UUID id) {
        applicationService.deleteInvoice(id);
    }
}
