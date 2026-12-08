package de.kirchrath.andy.contract.inbound;

import java.util.List;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.contract.api.ContractEventSource;
import de.kirchrath.andy.contract.services.ContractApplicationService;

@Component
public class ContractEventSourceProvider implements ContractEventSource {

    private final ContractApplicationService applicationService;

    public ContractEventSourceProvider(ContractApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public List<ContractEventDto> events() {
        return applicationService.events();
    }
}
