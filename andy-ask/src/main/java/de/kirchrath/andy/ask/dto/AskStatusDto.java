package de.kirchrath.andy.ask.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Whether a question to the life area can be answered: the area has an AI provider. */
public record AskStatusDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean configured) {
}
