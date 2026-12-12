package de.kirchrath.andy.analysis.services;

import java.util.Optional;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.analysis.api.TenantChatModel;
import de.kirchrath.andy.analysis.config.AiTestProperties;
import de.kirchrath.andy.analysis.converter.AiSettingConverter;
import de.kirchrath.andy.analysis.data.entity.AiSetting;
import de.kirchrath.andy.analysis.data.repository.AiSettingRepository;
import de.kirchrath.andy.analysis.dto.AiSettingDto;
import de.kirchrath.andy.analysis.dto.AiSettingUpdateDto;
import de.kirchrath.andy.analysis.dto.AiTestResultDto;
import de.kirchrath.andy.analysis.exception.AiSettingForbiddenException;
import de.kirchrath.andy.analysis.exception.AiSettingNotFoundException;
import de.kirchrath.andy.analysis.outbound.AiTestClient;
import de.kirchrath.andy.analysis.outbound.ChatModelFactory;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.platform.api.TenantRole;

/** The AI provider of the tenant of the context; only an owner may see, change and test it. */
@Service
@Transactional
public class AiSettingDomainService {

    private final AiSettingRepository repository;
    private final AiSettingConverter converter;
    private final TenantEncryption encryption;
    private final BaseUrlPolicy baseUrlPolicy;
    private final ChatModelFactory chatModelFactory;
    private final AiTestClient testClient;
    private final AiTestProperties testProperties;

    public AiSettingDomainService(AiSettingRepository repository, AiSettingConverter converter,
            TenantEncryption encryption, BaseUrlPolicy baseUrlPolicy, ChatModelFactory chatModelFactory,
            AiTestClient testClient, AiTestProperties testProperties) {
        this.repository = repository;
        this.converter = converter;
        this.encryption = encryption;
        this.baseUrlPolicy = baseUrlPolicy;
        this.chatModelFactory = chatModelFactory;
        this.testClient = testClient;
        this.testProperties = testProperties;
    }

    @Transactional(readOnly = true)
    public AiSettingDto get(TenantRole role) {
        checkOwner(role);
        return converter.toDto(findSetting(), baseUrlPolicy.ollamaAllowed());
    }

    /** Sets the provider; without a new API key the one set before stays. */
    public AiSettingDto save(AiSettingUpdateDto update, TenantRole role) {
        checkOwner(role);
        var setting = converter.applyUpdate(repository.findSetting().orElseGet(AiSetting.builder()::build), update);
        baseUrlPolicy.check(setting.type(), setting.baseUrl());
        var apiKey = AiSettingConverter.blankToNull(update.apiKey());
        if (apiKey != null) {
            setting = setting.toBuilder().apiKey(encryption.encrypt(apiKey)).build();
        }
        return converter.toDto(repository.save(setting), baseUrlPolicy.ollamaAllowed());
    }

    /** Asks the provider something small, to show the owner whether the setting works. */
    public AiTestResultDto test(TenantRole role) {
        checkOwner(role);
        var setting = findSetting();
        try {
            baseUrlPolicy.check(setting.type(), setting.baseUrl());
            var apiKey = apiKeyOf(setting);
            var client = ChatClient.create(
                    chatModelFactory.create(setting.type(), setting.baseUrl(), setting.model(), apiKey));
            return new AiTestResultDto(true, testClient.ask(client, testProperties.prompt(), testProperties.timeout()));
        } catch (RuntimeException e) {
            return new AiTestResultDto(false, String.valueOf(e.getMessage()));
        }
    }

    /** The chat model of the setting for the questions; empty if the tenant has no setting yet. */
    @Transactional(readOnly = true)
    public Optional<TenantChatModel> currentChatModel() {
        return repository.findSetting().map(setting -> {
            var apiKey = apiKeyOf(setting);
            var model = chatModelFactory.create(setting.type(), setting.baseUrl(), setting.model(), apiKey);
            return new TenantChatModel(model, setting.askMaxToolCalls(), setting.askMaxResults());
        });
    }

    private String apiKeyOf(AiSetting setting) {
        return setting.apiKey() == null ? null : encryption.decrypt(setting.apiKey());
    }

    private AiSetting findSetting() {
        return repository.findSetting()
                .orElseThrow(() -> new AiSettingNotFoundException("The tenant has no AI setting yet"));
    }

    private static void checkOwner(TenantRole role) {
        if (role != TenantRole.OWNER) {
            throw new AiSettingForbiddenException("Only an owner may see and change the AI setting");
        }
    }
}
