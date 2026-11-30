package de.kirchrath.andy.core.services;

import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class ElementTagApplicationService {

    private final ElementTagDomainService elementTagDomainService;

    public ElementTagApplicationService(ElementTagDomainService elementTagDomainService) {
        this.elementTagDomainService = elementTagDomainService;
    }

    /** Learns the tags of an element in the given life area (name of the enum). */
    public void learn(String area, List<String> tags) {
        elementTagDomainService.learn(area, tags);
    }
}
