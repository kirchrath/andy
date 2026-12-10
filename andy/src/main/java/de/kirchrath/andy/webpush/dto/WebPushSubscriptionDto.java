package de.kirchrath.andy.webpush.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** What a browser gives when it subscribes: the address of its push service and its keys. */
public record WebPushSubscriptionDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 2000) String endpoint,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String p256dh,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 200) String auth) {

    @Override
    public String toString() {
        return "WebPushSubscriptionDto[endpoint=" + endpoint + "]";
    }
}
