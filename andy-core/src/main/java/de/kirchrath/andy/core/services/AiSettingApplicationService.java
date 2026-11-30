package de.kirchrath.andy.core.services;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.core.dto.AiSettingDataDto;
import de.kirchrath.andy.core.dto.AiSettingListDto;
import de.kirchrath.andy.core.dto.AiTestResultDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;

@Service
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
public class AiSettingApplicationService {

    private final AiSettingDomainService aiSettingDomainService;

    public AiSettingApplicationService(AiSettingDomainService aiSettingDomainService) {
        this.aiSettingDomainService = aiSettingDomainService;
    }

    public AiSettingListDto findAiSettings() {
        return aiSettingDomainService.findAiSettings();
    }

    public void saveAiSetting(LifeAreaDto area, AiSettingDataDto data) {
        aiSettingDomainService.saveAiSetting(area, data);
    }

    public AiTestResultDto testAiSetting(LifeAreaDto area) {
        return aiSettingDomainService.testAiSetting(area);
    }
}
