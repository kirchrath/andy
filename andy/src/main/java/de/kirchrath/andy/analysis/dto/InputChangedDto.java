package de.kirchrath.andy.analysis.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Signal to the clients that an input was given or its status changed; they load the list via REST. */
public record InputChangedDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id) {
}
