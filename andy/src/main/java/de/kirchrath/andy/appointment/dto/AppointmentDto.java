package de.kirchrath.andy.appointment.dto;

import de.kirchrath.andy.appointment.api.AppointmentDataDto;
import de.kirchrath.andy.platform.api.AuditDto;
import io.swagger.v3.oas.annotations.media.Schema;

public record AppointmentDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AppointmentDataDto data,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
