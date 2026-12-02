package de.kirchrath.andy.core.services;

import java.util.Optional;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.platform.ai.JdbcAiProviders;
import de.kirchrath.andy.platform.secrets.SecretStore;

/** The API keys of the AI providers, one per life area, kept by the shell and handed over to the secret store. */
@Component
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
public class AiSecrets {

    /** The name of the secret that holds the API key of a life area. */
    private static final String SECRET_PREFIX = JdbcAiProviders.SECRET_PREFIX;

    private final SecretStore secretStore;

    public AiSecrets(SecretStore secretStore) {
        this.secretStore = secretStore;
    }

    public Optional<String> apiKey(LifeArea area) {
        return secretStore.get(SECRET_PREFIX + area);
    }
}
