package de.kirchrath.andy.analysis.outbound;

import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.analysis.api.TenantChatModel;
import de.kirchrath.andy.analysis.api.TenantChatModels;
import de.kirchrath.andy.analysis.data.repository.AiSettingRepository;
import de.kirchrath.andy.platform.api.TenantEncryption;

/** Builds the chat model of the AI setting of the tenant of the context; the API key is decrypted here and goes no further. */
@Component
public class AiTenantChatModels implements TenantChatModels {

    private final AiSettingRepository repository;
    private final TenantEncryption encryption;
    private final ChatModelFactory chatModelFactory;

    public AiTenantChatModels(AiSettingRepository repository, TenantEncryption encryption, ChatModelFactory chatModelFactory) {
        this.repository = repository;
        this.encryption = encryption;
        this.chatModelFactory = chatModelFactory;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TenantChatModel> current() {
        return repository.findSetting().map(setting -> {
            var apiKey = setting.apiKey() == null ? null : encryption.decrypt(setting.apiKey());
            var model = chatModelFactory.create(setting.type(), setting.baseUrl(), setting.model(), apiKey);
            return new TenantChatModel(model, setting.askMaxToolCalls(), setting.askMaxResults());
        });
    }
}
