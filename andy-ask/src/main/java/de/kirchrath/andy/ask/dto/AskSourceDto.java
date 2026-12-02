package de.kirchrath.andy.ask.dto;

import java.util.UUID;

/** An element the answer cites. */
public record AskSourceDto(UUID id, ElementKindDto kind, String title) {
}
