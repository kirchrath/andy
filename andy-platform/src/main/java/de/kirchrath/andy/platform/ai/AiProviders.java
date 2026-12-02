package de.kirchrath.andy.platform.ai;

/**
 * Where the AI provider of a life area comes from. The server edition reads it from the configuration
 * ({@link PropertiesAiProviders}); the local edition lets the user choose it in the application ({@link JdbcAiProviders}).
 * The areas are named by the names of the life areas ({@code PERSONAL}, {@code WORK}).
 */
public interface AiProviders {

    /** @throws IllegalStateException if the area has no (known) provider */
    AiProvider providerFor(String area);

    /** Whether the area has a usable provider; an area without one waits instead of failing (local edition). */
    default boolean isConfigured(String area) {
        return true;
    }
}
