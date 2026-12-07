package de.kirchrath.andy.platform.api;

import java.util.UUID;

/** An entity whose id is set before it is saved for the first time, if it has none yet (see {@code EntityIdCallback}). */
public interface EntityWithId<T extends EntityWithId<T>> {

    UUID id();

    T withId(UUID id);
}
