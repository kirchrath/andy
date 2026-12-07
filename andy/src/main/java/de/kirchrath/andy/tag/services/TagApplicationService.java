package de.kirchrath.andy.tag.services;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class TagApplicationService {

    private final TagDomainService domainService;

    public TagApplicationService(TagDomainService domainService) {
        this.domainService = domainService;
    }

    public void learn(List<String> names, OffsetDateTime usedAt) {
        domainService.learn(names, usedAt);
    }

    public List<String> newest(int limit) {
        return domainService.newest(limit);
    }
}
