package de.kirchrath.andy.alert.services;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.alert.dto.AlertDto;
import de.kirchrath.andy.alert.dto.AlertListDto;
import de.kirchrath.andy.alert.dto.AlertProjectUpdateDto;
import de.kirchrath.andy.alert.dto.AlertStatusDto;
import de.kirchrath.andy.alert.dto.LifeAreaDto;

@Service
public class AlertApplicationService {

    private final AlertDomainService alertDomainService;

    public AlertApplicationService(AlertDomainService alertDomainService) {
        this.alertDomainService = alertDomainService;
    }

    public AlertListDto listAlerts(
            List<AlertStatusDto> statuses, List<LifeAreaDto> areas, UUID project, Pageable pageable) {
        return alertDomainService.listAlerts(statuses, areas, project, pageable);
    }

    public AlertDto getAlert(UUID id) {
        return alertDomainService.getAlert(id);
    }

    public AlertDto acknowledgeAlert(UUID id) {
        return alertDomainService.acknowledgeAlert(id);
    }

    public AlertDto resolveAlert(UUID id) {
        return alertDomainService.resolveAlert(id);
    }

    public AlertDto updateAlertProject(UUID id, AlertProjectUpdateDto update) {
        return alertDomainService.updateAlertProject(id, update);
    }

    public AlertDto reopenAlert(UUID id) {
        return alertDomainService.reopenAlert(id);
    }
}
