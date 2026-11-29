package de.kirchrath.andy.core.dto;

import java.util.UUID;

/** The answer of the AI: an existing project, a new one to propose, or neither. */
public record ProjectDecisionDto(UUID projectId, ProjectSuggestionDto proposal) {
}
