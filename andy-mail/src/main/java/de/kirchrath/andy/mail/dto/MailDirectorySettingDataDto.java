package de.kirchrath.andy.mail.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * @param path directory with the emails as {@code *.txt} files
 * @param area life area of all emails of the directory
 */
public record MailDirectorySettingDataDto(
        @NotBlank @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String path, @NotNull @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LifeAreaDto area) {
}
