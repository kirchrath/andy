package de.kirchrath.andy.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Without {@code maxFileSizeBytes} the default of the service applies ({@code app.tenant.default-max-file-size-bytes}). */
public record TenantCreateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 100) @NotBlank @Size(max = 100) String name,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Positive Long maxFileSizeBytes,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Boolean ollamaAllowed,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 254) @NotBlank @Email @Size(max = 254)
        String ownerEmail,
        @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 2000) @Size(max = 2000) String note) {
}
