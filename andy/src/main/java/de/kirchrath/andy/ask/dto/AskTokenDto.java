package de.kirchrath.andy.ask.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** The data of the event {@code token}: a part of the answer. */
public record AskTokenDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String text) {
}
