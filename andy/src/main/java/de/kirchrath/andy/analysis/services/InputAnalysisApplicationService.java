package de.kirchrath.andy.analysis.services;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.analysis.dto.AnalysisRequestDto;
import de.kirchrath.andy.analysis.dto.InputElementDto;

@Service
public class InputAnalysisApplicationService {

    private final InputAnalysisDomainService domainService;

    public InputAnalysisApplicationService(InputAnalysisDomainService domainService) {
        this.domainService = domainService;
    }

    public void plan() {
        domainService.plan();
    }

    public AnalysisRequestDto begin(UUID id) {
        return domainService.begin(id);
    }

    public void complete(UUID id, List<InputElementDto> elements) {
        domainService.complete(id, elements);
    }

    public void postpone(UUID id, boolean aiAddressUnknown) {
        domainService.postpone(id, aiAddressUnknown);
    }

    public void fail(UUID id, String reason) {
        domainService.fail(id, reason);
    }
}
