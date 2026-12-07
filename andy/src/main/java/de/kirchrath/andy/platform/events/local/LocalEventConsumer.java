package de.kirchrath.andy.platform.events.local;

import java.lang.reflect.InvocationTargetException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.events.EventTenant;
import tools.jackson.databind.json.JsonMapper;

/**
 * Hands the events of its topics to one handler, in the order they were published, and remembers the position. A failing
 * handler is tried again (like the retry topics of the server edition); an event that still fails goes to the dead letters
 * and the handler continues with the next one. Each event is delivered at least once: after a crash between handling and
 * remembering it is delivered again, so handlers must cope with that (they do, they check the version of the element).
 */
public class LocalEventConsumer {

    private static final Logger LOG = LoggerFactory.getLogger(LocalEventConsumer.class);
    private static final int BATCH = 100;

    private final LocalEventLog log;
    private final JsonMapper jsonMapper;
    private final LocalSubscription subscription;
    private final LocalEventBusProperties properties;
    private final Sleeper sleeper;
    private final EventTenant eventTenant;
    private final CurrentUser currentUser;

    public LocalEventConsumer(
            LocalEventLog log,
            JsonMapper jsonMapper,
            LocalSubscription subscription,
            LocalEventBusProperties properties,
            Sleeper sleeper,
            EventTenant eventTenant,
            CurrentUser currentUser) {
        this.eventTenant = eventTenant;
        this.currentUser = currentUser;
        this.log = log;
        this.jsonMapper = jsonMapper;
        this.subscription = subscription;
        this.properties = properties;
        this.sleeper = sleeper;
    }

    public String name() {
        return subscription.consumer();
    }

    /** Handles the events published since the last call; returns how many there were. */
    public int poll() throws InterruptedException {
        var events = log.next(subscription.topics(), log.offset(name()), BATCH);
        for (var event : events) {
            handle(event);
            log.saveOffset(name(), event.id());
        }
        return events.size();
    }

    private void handle(LoggedEvent event) throws InterruptedException {
        Exception failure = null;
        for (var attempt = 0; attempt <= properties.retries(); attempt++) {
            if (attempt > 0) {
                sleeper.sleep(properties.retryDelay());
            }
            try {
                invoke(event);
                return;
            } catch (Exception exception) {
                failure = exception;
                LOG.warn("{} failed to handle event {} of {} (attempt {})", name(), event.id(), event.topic(), attempt + 1, exception);
            }
        }
        LOG.error("{} gave up on event {} of {}; it is kept in the dead letters", name(), event.id(), event.topic());
        log.deadLetter(name(), event, String.valueOf(failure));
    }

    private void invoke(LoggedEvent event) throws Exception {
        var value = jsonMapper.readValue(event.payload(), subscription.eventType());
        eventTenant.set(event.tenantId());
        currentUser.setEventUser(event.userId());
        try {
            subscription.method().invoke(subscription.bean(), value);
        } catch (InvocationTargetException exception) {
            throw exception.getCause() instanceof Exception cause ? cause : exception;
        } finally {
            eventTenant.clear();
            currentUser.clearEventUser();
        }
    }
}
