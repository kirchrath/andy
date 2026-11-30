package de.kirchrath.andy.platform.events.local;

import java.util.UUID;

/** An event in the log of the local event bus: the position, the topic, the key and the JSON of the event. */
public record LoggedEvent(long id, String topic, UUID key, String payload) {
}
