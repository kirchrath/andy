package de.kirchrath.andy.analysis.services;

import java.util.UUID;

/** Raised inside the transaction when an input was given or changed; the clients are told after the commit. */
public record InputChangedEvent(UUID id) {
}
