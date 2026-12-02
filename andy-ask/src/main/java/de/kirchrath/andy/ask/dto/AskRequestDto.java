package de.kirchrath.andy.ask.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/** A question in the conversation of one life area; the last message is the question. */
public record AskRequestDto(
        @NotNull LifeAreaDto area,
        @NotEmpty @Valid List<AskMessageDto> messages) {
}
