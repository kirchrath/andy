package de.kirchrath.andy.platform.events.local;

import java.time.Duration;

/** Waits between two attempts; replaced in tests. */
@FunctionalInterface
public interface Sleeper {

    void sleep(Duration duration) throws InterruptedException;
}
