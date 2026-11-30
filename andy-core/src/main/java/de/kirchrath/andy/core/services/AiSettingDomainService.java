package de.kirchrath.andy.core.services;

import java.util.Arrays;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.core.config.AiTestProperties;
import de.kirchrath.andy.core.converter.AiSettingConverter;
import de.kirchrath.andy.core.converter.LifeAreaConverter;
import de.kirchrath.andy.core.data.repository.AiSettingRepository;
import de.kirchrath.andy.core.dto.AiSettingDataDto;
import de.kirchrath.andy.core.dto.AiSettingListDto;
import de.kirchrath.andy.core.dto.AiTestResultDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.outbound.AiTestClient;
import de.kirchrath.andy.core.outbound.AreaChatClients;

/** The AI settings of the local edition: which provider analyzes the inputs of which life area. */
@Service
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
@Transactional
public class AiSettingDomainService {

    private final AiSettingRepository aiSettingRepository;
    private final AiSettingConverter aiSettingConverter;
    private final LifeAreaConverter lifeAreaConverter;
    private final AiSecrets aiSecrets;
    private final AreaChatClients areaChatClients;
    private final AiTestProperties aiTestProperties;
    private final AiTestClient aiTestClient;

    public AiSettingDomainService(
            AiSettingRepository aiSettingRepository,
            AiSettingConverter aiSettingConverter,
            LifeAreaConverter lifeAreaConverter,
            AiSecrets aiSecrets,
            AreaChatClients areaChatClients,
            AiTestProperties aiTestProperties,
            AiTestClient aiTestClient) {
        this.aiSettingRepository = aiSettingRepository;
        this.aiSettingConverter = aiSettingConverter;
        this.lifeAreaConverter = lifeAreaConverter;
        this.aiSecrets = aiSecrets;
        this.areaChatClients = areaChatClients;
        this.aiTestProperties = aiTestProperties;
        this.aiTestClient = aiTestClient;
    }

    @Transactional(readOnly = true)
    public AiSettingListDto findAiSettings() {
        var items = Arrays.stream(LifeArea.values())
                .map(area -> aiSettingConverter.toListItem(
                        area,
                        aiSettingRepository.findByArea(area).orElse(null),
                        aiSecrets.apiKey(area).isPresent()))
                .toList();
        return new AiSettingListDto(items);
    }

    public void saveAiSetting(LifeAreaDto areaDto, AiSettingDataDto data) {
        var area = lifeAreaConverter.toEntity(areaDto);
        var chosen = aiSettingConverter.toEntity(area, data);
        var setting = aiSettingRepository.findByArea(area)
                .map(existing -> existing.toBuilder()
                        .type(chosen.type())
                        .baseUrl(chosen.baseUrl())
                        .model(chosen.model())
                        .build())
                .orElse(chosen);
        aiSettingRepository.save(setting);
    }

    /** Asks the provider of the area something small, to show the user whether the setting works. */
    public AiTestResultDto testAiSetting(LifeAreaDto areaDto) {
        try {
            // The client is looked up here, inside the transaction; only the call itself waits for the provider.
            var client = areaChatClients.of(lifeAreaConverter.toEntity(areaDto));
            return new AiTestResultDto(
                    true, aiTestClient.ask(client, aiTestProperties.prompt(), aiTestProperties.timeout()));
        } catch (RuntimeException exception) {
            return new AiTestResultDto(false, String.valueOf(exception.getMessage()));
        }
    }
}
