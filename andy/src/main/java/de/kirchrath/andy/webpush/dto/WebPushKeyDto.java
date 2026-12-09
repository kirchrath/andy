package de.kirchrath.andy.webpush.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** The public key (base64url, uncompressed point) a browser needs to subscribe. */
public record WebPushKeyDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String publicKey) {
}
