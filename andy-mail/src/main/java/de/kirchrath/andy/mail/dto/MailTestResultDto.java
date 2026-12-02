package de.kirchrath.andy.mail.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param ok      whether the account could be reached and the folder opened
 * @param message empty on success, otherwise why not
 */
public record MailTestResultDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean ok,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String message) {
}
