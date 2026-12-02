package de.kirchrath.andy.core.services;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.config.AiProperties;
import de.kirchrath.andy.core.config.AiProviders;
import de.kirchrath.andy.core.data.entity.AiProviderType;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.repository.AiSettingRepository;
import de.kirchrath.andy.core.exception.AiNotConfiguredException;

/** The providers the user chose in the application (local edition); the API key comes from the secret store. */
@Component
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
// A missing setting is an answer for the connection test, not a reason to roll back the transaction it runs in.
@Transactional(propagation = Propagation.MANDATORY, noRollbackFor = AiNotConfiguredException.class)
public class DatabaseAiProviders implements AiProviders {

    private final AiSettingRepository aiSettingRepository;
    private final AiSecrets aiSecrets;

    public DatabaseAiProviders(AiSettingRepository aiSettingRepository, AiSecrets aiSecrets) {
        this.aiSettingRepository = aiSettingRepository;
        this.aiSecrets = aiSecrets;
    }

    @Override
    public AiProperties.Provider providerFor(LifeArea area) {
        var setting = aiSettingRepository.findByArea(area)
                .orElseThrow(() -> new AiNotConfiguredException("No AI provider chosen for life area " + area));
        var apiKey = aiSecrets.apiKey(area);
        if (setting.type() != AiProviderType.OLLAMA && apiKey.isEmpty()) {
            throw new AiNotConfiguredException("No API key for the AI provider of life area " + area);
        }
        return new AiProperties.Provider(
                AiProperties.Type.valueOf(setting.type().name()), setting.baseUrl(), setting.model(), apiKey.orElse(null));
    }

    @Override
    public boolean isConfigured(LifeArea area) {
        try {
            providerFor(area);
            return true;
        } catch (AiNotConfiguredException exception) {
            return false;
        }
    }
}
