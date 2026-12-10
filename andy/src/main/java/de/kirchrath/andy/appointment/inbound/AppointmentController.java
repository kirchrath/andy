package de.kirchrath.andy.appointment.inbound;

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

import de.kirchrath.andy.appointment.dto.AppointmentDto;
import de.kirchrath.andy.appointment.dto.AppointmentListDto;
import de.kirchrath.andy.appointment.dto.AppointmentPeriodDto;
import de.kirchrath.andy.appointment.dto.AppointmentUpdateDto;
import de.kirchrath.andy.appointment.services.AppointmentApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The appointments of a tenant; the tenant in the path is checked by the platform (not a member: 404). */
@RestController
@RequestMapping("/t/{tenantId}/appointments")
@Tag(name = "Appointments")
public class AppointmentController {

    private static final String ID = "/{id}";

    private final AppointmentApplicationService applicationService;

    public AppointmentController(AppointmentApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listAppointments",
            parameters = {
                @Parameter(name = "page", in = ParameterIn.QUERY,
                        schema = @Schema(type = "integer", minimum = "0", defaultValue = "0")),
                @Parameter(name = "size", in = ParameterIn.QUERY, schema = @Schema(type = "integer", minimum = "1"))
            },
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public AppointmentListDto listAppointments(@PathVariable UUID tenantId,
            @RequestParam(defaultValue = "UPCOMING") AppointmentPeriodDto period,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) UUID project,
            @Parameter(hidden = true) Pageable pageable) {
        return applicationService.listAppointments(period, tag, project, pageable);
    }

    @GetMapping(path = "/tags", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listAppointmentTags",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public List<String> listAppointmentTags(@PathVariable UUID tenantId) {
        return applicationService.listTags();
    }

    @GetMapping(path = "/range", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listAppointmentsInRange",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public AppointmentListDto listAppointmentsInRange(@PathVariable UUID tenantId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to) {
        return applicationService.listAppointmentsInRange(from, to);
    }

    @GetMapping(path = ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "getAppointment",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public AppointmentDto getAppointment(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.getAppointment(id);
    }

    @PutMapping(path = ID, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "updateAppointment",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public AppointmentDto updateAppointment(@PathVariable UUID tenantId, @PathVariable UUID id,
            @Valid @RequestBody AppointmentUpdateDto update) {
        return applicationService.updateAppointment(id, update);
    }

    @PostMapping(path = ID + "/cancel", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "cancelAppointment",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public AppointmentDto cancelAppointment(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.cancelAppointment(id);
    }

    @PostMapping(path = ID + "/restore", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "restoreAppointment",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public AppointmentDto restoreAppointment(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.restoreAppointment(id);
    }
}
