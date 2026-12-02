package de.kirchrath.andy.mail.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * @param username address used to sign in
 * @param host     IMAP host, reached with TLS
 * @param port     IMAP port
 * @param folder   folder whose new emails are fetched
 * @param area     life area of all emails of the account, so no email lands in an unintended area
 */
public record MailAccountSettingDataDto(
        @NotBlank @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String username,
        @NotBlank @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String host,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @Min(1) @Max(65535) int port,
        @NotBlank @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String folder,
        @NotNull @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LifeAreaDto area) {
}
