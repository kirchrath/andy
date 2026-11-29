package de.kirchrath.andy.alert.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.alert.dto.core.AlertEventDto;

@Service
public class CoreAlertApplicationService {

    private final CoreAlertDomainService coreAlertDomainService;

    public CoreAlertApplicationService(CoreAlertDomainService coreAlertDomainService) {
        this.coreAlertDomainService = coreAlertDomainService;
    }

    public void process(AlertEventDto event) {
        coreAlertDomainService.process(event);
    }
}
