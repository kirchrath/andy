package de.kirchrath.andy.project.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Signal to the clients that a project was created or changed; they load it via REST. */
public record ProjectChangedDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id) {
}
