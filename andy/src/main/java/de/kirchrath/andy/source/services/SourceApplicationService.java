package de.kirchrath.andy.source.services;

import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.platform.api.OAuthState;

import de.kirchrath.andy.platform.api.ResourceReferenceDto;
import de.kirchrath.andy.source.dto.SourceConnectDto;
import de.kirchrath.andy.source.dto.SourceCreateDto;
import de.kirchrath.andy.source.dto.SourceDto;
import de.kirchrath.andy.source.dto.SourceListDto;
import de.kirchrath.andy.source.dto.SourceTestResultDto;
import de.kirchrath.andy.source.dto.SourceUpdateDto;

@Service
public class SourceApplicationService {

    private final SourceDomainService domainService;

    public SourceApplicationService(SourceDomainService domainService) {
        this.domainService = domainService;
    }

    public SourceListDto listSources() {
        return domainService.listSources();
    }

    public SourceDto getSource(UUID id) {
        return domainService.getSource(id);
    }

    public ResourceReferenceDto createSource(SourceCreateDto create) {
        return domainService.createSource(create);
    }

    public SourceDto updateSource(UUID id, SourceUpdateDto update) {
        return domainService.updateSource(id, update);
    }

    public SourceTestResultDto testSource(UUID id) {
        return domainService.testSource(id);
    }

    public SourceConnectDto connectSource(UUID id) {
        return domainService.connectSource(id);
    }

    public void completeConnection(OAuthState.Content content, String code) {
        domainService.completeConnection(content, code);
    }

    public void deleteSource(UUID id) {
        domainService.deleteSource(id);
    }
}
