package de.kirchrath.andy.platform.events.local;

import java.util.UUID;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;
import tools.jackson.databind.json.JsonMapper;

/** Writes the events with the tenant of the current context to the log of the database (local edition) and wakes the handlers. */
public class LocalEventPublisher implements EventPublisher {

    private final LocalEventLog log;
    private final JsonMapper jsonMapper;
    private final Runnable wakeHandlers;
    private final TenantContext context;

    public LocalEventPublisher(LocalEventLog log, JsonMapper jsonMapper, Runnable wakeHandlers, TenantContext context) {
        this.log = log;
        this.context = context;
        this.jsonMapper = jsonMapper;
        this.wakeHandlers = wakeHandlers;
    }

    @Override
    public void publish(String topic, UUID key, Object event) {
        log.append(topic, key, context.current().orElse(null), jsonMapper.writeValueAsString(event));
        wakeHandlers.run();
    }
}
