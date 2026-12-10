package de.kirchrath.andy.analysis.services;

import java.util.UUID;

/** Raised inside the transaction when the planner gives an input to the workers; the job is published after the commit. */
public record InputQueuedEvent(UUID id) {
}
