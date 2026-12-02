package de.kirchrath.andy.ask.services;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.ask.dto.ElementKindDto;
import de.kirchrath.andy.ask.dto.ElementSearchDto;
import de.kirchrath.andy.ask.dto.ElementSearchResultDto;
import de.kirchrath.andy.ask.dto.ElementViewDto;
import de.kirchrath.andy.ask.dto.LifeAreaDto;

/** The lookups of the tools of the model. */
@Service
public class AskQueryApplicationService {

    private final AskQueryDomainService askQueryDomainService;

    public AskQueryApplicationService(AskQueryDomainService askQueryDomainService) {
        this.askQueryDomainService = askQueryDomainService;
    }

    public ElementSearchResultDto search(LifeAreaDto area, ElementSearchDto search) {
        return askQueryDomainService.search(area, search);
    }

    public Map<ElementKindDto, Long> count(LifeAreaDto area, ElementSearchDto search) {
        return askQueryDomainService.count(area, search);
    }

    public Optional<ElementViewDto> get(LifeAreaDto area, UUID id) {
        return askQueryDomainService.get(area, id);
    }

    public List<String> tags(LifeAreaDto area) {
        return askQueryDomainService.tags(area);
    }
}
