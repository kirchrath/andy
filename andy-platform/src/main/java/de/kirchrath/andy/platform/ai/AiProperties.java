package de.kirchrath.andy.platform.ai;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;

/**
 * @param providers the AI providers by their name
 * @param areas     the name of the provider of each life area (by the name of the area); every area needs one
 */
@Validated
@ConfigurationProperties("app.ai")
public record AiProperties(Map<String, @Valid AiProvider> providers, Map<String, String> areas) {

    /** The names of the life areas; the server edition does not start if one of them has no provider. */
    public static final List<String> AREAS = List.of("PERSONAL", "WORK");

    public AiProperties {
        providers = providers == null ? Map.of() : Map.copyOf(providers);
        // Environment variables (APP_AI_AREAS_WORK) arrive in lower case; the areas are named in upper case.
        areas = areas == null
                ? Map.of()
                : areas.entrySet().stream().collect(Collectors.toUnmodifiableMap(
                        entry -> entry.getKey().toUpperCase(Locale.ROOT), Map.Entry::getValue));
    }
}
