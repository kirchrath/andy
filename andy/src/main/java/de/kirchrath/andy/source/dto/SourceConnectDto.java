package de.kirchrath.andy.source.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** The address at which the member gives the consent for a source of Gmail or Microsoft. */
public record SourceConnectDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String url) {
}
