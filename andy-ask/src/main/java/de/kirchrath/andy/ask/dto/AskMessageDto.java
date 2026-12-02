package de.kirchrath.andy.ask.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A message of the conversation. */
public record AskMessageDto(
        @NotNull AskRoleDto role,
        @NotBlank @Size(max = 10_000) String content) {
}
