package de.kirchrath.andy.source.services;

import org.springframework.stereotype.Service;

@Service
public class SourcePollApplicationService {

    private final SourcePollDomainService domainService;

    public SourcePollApplicationService(SourcePollDomainService domainService) {
        this.domainService = domainService;
    }

    public void poll() {
        domainService.poll();
    }
}
