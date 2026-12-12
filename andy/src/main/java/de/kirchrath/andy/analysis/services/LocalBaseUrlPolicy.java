package de.kirchrath.andy.analysis.services;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;

/** The local edition runs on the computer of its user: every address is fine, e.g. Ollama on localhost. */
@Component
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
public class LocalBaseUrlPolicy implements BaseUrlPolicy {

    @Override
    public boolean ollamaAllowed() {
        return true;
    }

    @Override
    public void check(AiProviderType type, String baseUrl) {
        // Nothing to check.
    }
}
