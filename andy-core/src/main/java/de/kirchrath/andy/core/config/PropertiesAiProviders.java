package de.kirchrath.andy.core.config;

import de.kirchrath.andy.core.data.entity.LifeArea;

/** The providers of {@code app.ai}, the settings of the server edition. */
public class PropertiesAiProviders implements AiProviders {

    private final AiProperties aiProperties;

    public PropertiesAiProviders(AiProperties aiProperties) {
        this.aiProperties = aiProperties;
    }

    @Override
    public AiProperties.Provider providerFor(LifeArea area) {
        var name = aiProperties.areas().get(area);
        if (name == null) {
            throw new IllegalStateException("No AI provider configured for life area " + area
                    + " (app.ai.areas." + area + ")");
        }
        var provider = aiProperties.providers().get(name);
        if (provider == null) {
            throw new IllegalStateException("Unknown AI provider '" + name + "' for life area " + area
                    + " (app.ai.providers." + name + ")");
        }
        return provider;
    }
}
