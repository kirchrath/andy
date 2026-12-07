package de.kirchrath.andy.analysis.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.analysis.dto.AiSettingDto;
import de.kirchrath.andy.analysis.dto.AiSettingUpdateDto;
import de.kirchrath.andy.analysis.dto.AiTestResultDto;
import de.kirchrath.andy.platform.api.TenantRole;

@Service
public class AiSettingApplicationService {

    private final AiSettingDomainService domainService;

    public AiSettingApplicationService(AiSettingDomainService domainService) {
        this.domainService = domainService;
    }

    public AiSettingDto get(TenantRole role) {
        return domainService.get(role);
    }

    public AiSettingDto save(AiSettingUpdateDto update, TenantRole role) {
        return domainService.save(update, role);
    }

    public AiTestResultDto test(TenantRole role) {
        return domainService.test(role);
    }
}
