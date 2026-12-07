package de.kirchrath.andy.platform.events.local;

import java.util.UUID;

/**
 * An event in the log of the local event bus: the position, the topic, the key, the tenant (none for global events), the
 * user that caused it (none without a user) and the JSON of the event.
 */
public record LoggedEvent(long id, String topic, UUID key, UUID tenantId, String userId, String payload) {
}
