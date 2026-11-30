package de.kirchrath.andy.platform.events.local;

import java.util.UUID;

import de.kirchrath.andy.platform.events.EventPublisher;
import tools.jackson.databind.json.JsonMapper;

/** Writes the events to the log of the database (local edition) and wakes the handlers. */
public class LocalEventPublisher implements EventPublisher {

    private final LocalEventLog log;
    private final JsonMapper jsonMapper;
    private final Runnable wakeHandlers;

    public LocalEventPublisher(LocalEventLog log, JsonMapper jsonMapper, Runnable wakeHandlers) {
        this.log = log;
        this.jsonMapper = jsonMapper;
        this.wakeHandlers = wakeHandlers;
    }

    @Override
    public void publish(String topic, UUID key, Object event) {
        log.append(topic, key, jsonMapper.writeValueAsString(event));
        wakeHandlers.run();
    }
}
