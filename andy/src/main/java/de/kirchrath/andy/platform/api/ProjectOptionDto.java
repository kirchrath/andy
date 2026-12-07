package de.kirchrath.andy.platform.api;

import java.util.UUID;

/** A project an element may belong to, as the analysis offers it to the AI. */
public record ProjectOptionDto(UUID id, String name, String description) {
}
