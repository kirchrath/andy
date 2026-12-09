package de.kirchrath.andy.analysis.inbound;

import java.util.Optional;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.api.TenantChatModel;
import de.kirchrath.andy.analysis.api.TenantChatModels;
import de.kirchrath.andy.analysis.services.AiSettingApplicationService;

/** The chat model of the AI setting of the tenant of the context; the API key is decrypted in the setting service and goes no further. */
@Component
public class AiTenantChatModels implements TenantChatModels {

    private final AiSettingApplicationService service;

    public AiTenantChatModels(AiSettingApplicationService service) {
        this.service = service;
    }

    @Override
    public Optional<TenantChatModel> current() {
        return service.currentChatModel();
    }
}
