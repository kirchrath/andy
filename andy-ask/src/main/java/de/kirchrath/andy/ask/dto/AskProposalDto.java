package de.kirchrath.andy.ask.dto;

import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A change the model proposes; the user confirms it on a card, the frontend executes it with the endpoints of the element
 * services. {@code CREATE}: {@code text} is the sentence for the quick input (the analysis decides what it becomes).
 * {@code COMPLETE_TASK}, {@code REOPEN_TASK}, {@code CHANGE_TAGS}, {@code SET_PROJECT}: {@code elementId}, {@code elementKind}
 * and {@code elementTitle} name the element; {@code addTags}/{@code removeTags} change its tags; {@code projectId} is the new
 * project (none removes it). {@code projectName} names {@code projectId}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AskProposalDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AskProposalTypeDto type,
        String text,
        UUID elementId,
        ElementKindDto elementKind,
        String elementTitle,
        List<String> addTags,
        List<String> removeTags,
        UUID projectId,
        String projectName) {
}
