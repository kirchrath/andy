package de.kirchrath.andy.platform.ai;

/** The providers of {@code app.ai}, the settings of the server edition. */
public class PropertiesAiProviders implements AiProviders {

    private final AiProperties aiProperties;

    public PropertiesAiProviders(AiProperties aiProperties) {
        this.aiProperties = aiProperties;
    }

    @Override
    public AiProvider providerFor(String area) {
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
