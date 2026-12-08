package de.kirchrath.andy.analysis.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.analysis.dto.ElementTypeDto;
import de.kirchrath.andy.analysis.dto.ElementTypeSettingDto;
import de.kirchrath.andy.analysis.dto.ElementTypeSettingListDto;
import de.kirchrath.andy.platform.api.TenantRole;

@Service
public class ElementTypeApplicationService {

    private final ElementTypeDomainService domainService;

    public ElementTypeApplicationService(ElementTypeDomainService domainService) {
        this.domainService = domainService;
    }

    public ElementTypeSettingListDto list(TenantRole role) {
        return domainService.list(role);
    }

    public ElementTypeSettingDto set(ElementTypeDto type, boolean active, TenantRole role) {
        return domainService.set(type, active, role);
    }

    public boolean isEnabled(ElementTypeDto type) {
        return domainService.isEnabled(type);
    }
}
