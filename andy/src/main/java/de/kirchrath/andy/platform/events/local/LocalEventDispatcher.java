package de.kirchrath.andy.platform.events.local;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.events.EventTenant;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs one thread per handler. A handler works through its events in order and, when there are none, waits until an event is
 * published or the poll interval is over (so events that arrive while the application is busy are never missed).
 */
public class LocalEventDispatcher implements SmartLifecycle {

    private static final Logger LOG = LoggerFactory.getLogger(LocalEventDispatcher.class);
    private static final Duration STOP_WAIT = Duration.ofSeconds(10);

    private final LocalEventLog log;
    private final JsonMapper jsonMapper;
    private final Supplier<List<LocalSubscription>> subscriptions;
    private final LocalEventBusProperties properties;
    private final EventTenant eventTenant;
    private final CurrentUser currentUser;
    private final List<Thread> threads = new ArrayList<>();
    private volatile boolean running;

    public LocalEventDispatcher(
            LocalEventLog log,
            JsonMapper jsonMapper,
            Supplier<List<LocalSubscription>> subscriptions,
            LocalEventBusProperties properties,
            EventTenant eventTenant,
            CurrentUser currentUser) {
        this.log = log;
        this.eventTenant = eventTenant;
        this.currentUser = currentUser;
        this.jsonMapper = jsonMapper;
        this.subscriptions = subscriptions;
        this.properties = properties;
    }

    @Override
    public synchronized void start() {
        running = true;
        for (var subscription : subscriptions.get()) {
            var consumer = new LocalEventConsumer(log, jsonMapper, subscription, properties, this::sleep, eventTenant,
                    currentUser);
            threads.add(Thread.ofVirtual().name("events-" + consumer.name()).start(() -> run(consumer)));
        }
    }

    @Override
    public synchronized void stop() {
        running = false;
        threads.forEach(Thread::interrupt);
        for (var thread : threads) {
            try {
                thread.join(STOP_WAIT);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        threads.clear();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    /** Wakes the handlers: an event was published. */
    public synchronized void wake() {
        threads.forEach(LockSupport::unpark);
    }

    private void sleep(Duration duration) throws InterruptedException {
        Thread.sleep(duration);
    }

    private void run(LocalEventConsumer consumer) {
        try {
            while (running) {
                if (pollQuietly(consumer) == 0) {
                    LockSupport.parkNanos(properties.pollInterval().toNanos());
                }
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    /** A failure of the database must not end the handler; it tries again after the poll interval. */
    private int pollQuietly(LocalEventConsumer consumer) throws InterruptedException {
        try {
            return consumer.poll();
        } catch (RuntimeException exception) {
            LOG.error("{} could not read the events; trying again", consumer.name(), exception);
            return 0;
        }
    }
}
