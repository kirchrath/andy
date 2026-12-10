package de.kirchrath.andy.oauthapp.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param clientId     the client id of the application at the provider
 * @param clientSecret a new secret; without one the secret set before stays (an application without a secret has none)
 */
public record OAuthApplicationUpdateDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 500) String clientId,
        @Size(max = 1000) String clientSecret) {
}
