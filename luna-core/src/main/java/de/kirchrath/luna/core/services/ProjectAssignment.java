package de.kirchrath.luna.core.services;

import java.util.UUID;

import de.kirchrath.luna.core.dto.ProjectProposalEventDto;

/**
 * The project of the elements of an input.
 *
 * @param projectId the project, {@code null} for none
 * @param proposal  the proposal of a new project that has to be published before the elements, otherwise {@code null}
 */
public record ProjectAssignment(UUID projectId, ProjectProposalEventDto proposal) {
}
