package de.kirchrath.andy.core.config;

import de.kirchrath.andy.core.data.entity.LifeArea;

/**
 * Where the AI provider of a life area comes from. The server edition reads it from the configuration
 * ({@link PropertiesAiProviders}); the local edition lets the user choose it in the application.
 */
public interface AiProviders {

    /** @throws IllegalStateException if the area has no (known) provider */
    AiProperties.Provider providerFor(LifeArea area);

    /** Whether the area has a usable provider; an area without one waits instead of failing (local edition). */
    default boolean isConfigured(LifeArea area) {
        return true;
    }
}
