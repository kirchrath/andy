package de.kirchrath.andy.target.services;

import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.platform.api.OAuthState;
import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.target.dto.TargetConnectDto;
import de.kirchrath.andy.target.dto.TargetCreateDto;
import de.kirchrath.andy.target.dto.TargetDto;
import de.kirchrath.andy.target.dto.TargetListDto;
import de.kirchrath.andy.target.dto.TargetTestResultDto;
import de.kirchrath.andy.target.dto.TargetUpdateDto;

@Service
public class TargetApplicationService {

    private final TargetDomainService domainService;

    public TargetApplicationService(TargetDomainService domainService) {
        this.domainService = domainService;
    }

    public TargetListDto listTargets() {
        return domainService.listTargets();
    }

    public TargetDto getTarget(UUID id) {
        return domainService.getTarget(id);
    }

    public ResourceReferenceDto createTarget(TargetCreateDto create) {
        return domainService.createTarget(create);
    }

    public TargetDto updateTarget(UUID id, TargetUpdateDto update) {
        return domainService.updateTarget(id, update);
    }

    public TargetTestResultDto testTarget(UUID id) {
        return domainService.testTarget(id);
    }

    public TargetConnectDto connectTarget(UUID id) {
        return domainService.connectTarget(id);
    }

    public void completeConnection(OAuthState.Content content, String code) {
        domainService.completeConnection(content, code);
    }

    public void deleteTarget(UUID id) {
        domainService.deleteTarget(id);
    }
}
