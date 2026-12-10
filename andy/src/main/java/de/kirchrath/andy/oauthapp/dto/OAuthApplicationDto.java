package de.kirchrath.andy.oauthapp.dto;

import de.kirchrath.andy.platform.api.AuditDto;
import io.swagger.v3.oas.annotations.media.Schema;

/** The OAuth application of a tenant at a provider; the secret is never shown, only whether one is set. */
public record OAuthApplicationDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) OAuthProviderDto provider,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String clientId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean clientSecretSet,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditDto audit) {
}
