package de.kirchrath.andy.analysis.services;

import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.analysis.dto.InputCreateDto;
import de.kirchrath.andy.analysis.dto.InputListDto;
import de.kirchrath.andy.platform.api.ResourceReferenceDto;

@Service
public class InputApplicationService {

    private final InputDomainService domainService;

    public InputApplicationService(InputDomainService domainService) {
        this.domainService = domainService;
    }

    public ResourceReferenceDto create(InputCreateDto create) {
        return domainService.create(create);
    }

    public InputListDto list(Pageable pageable) {
        return domainService.list(pageable);
    }

    public void retry(UUID id) {
        domainService.retry(id);
    }

    public void createFromSource(de.kirchrath.andy.source.api.SourceInputEventDto event) {
        domainService.createFromSource(event);
    }
}
