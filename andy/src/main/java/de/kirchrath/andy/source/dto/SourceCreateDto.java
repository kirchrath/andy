package de.kirchrath.andy.source.dto;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A new source. A mail source (IMAP) needs {@code host}; {@code port} is 993 if missing, {@code mailbox} INBOX. A calendar
 * source (CalDAV) needs the https {@code url} of the calendar. A source of Gmail or Microsoft has no password: the member connects it at the provider afterwards. Connections always use TLS. {@code since} is the day from
 * which entries are read the first time.
 */
public record SourceCreateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull SourceTypeDto type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 255) String host,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 2000) String url,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Min(1) @Max(65_535) Integer port,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 255) String username,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 1000) String password,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 255) String mailbox,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 50) List<@Size(max = 200) String> excludedSenders,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 50) List<@Size(max = 200) String> excludedSubjects,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 50) List<@Size(max = 200) String> excludedTexts,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull LocalDate since) {
}
