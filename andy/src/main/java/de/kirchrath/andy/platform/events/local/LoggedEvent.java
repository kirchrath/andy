package de.kirchrath.andy.platform.events.local;

import java.util.UUID;

/**
 * An event in the log of the local event bus: the position, the topic, the key, the tenant (none for global events) and the
 * JSON of the event.
 */
public record LoggedEvent(long id, String topic, UUID key, UUID tenantId, String payload) {
}
