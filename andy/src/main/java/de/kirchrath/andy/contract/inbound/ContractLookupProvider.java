package de.kirchrath.andy.contract.inbound;

import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.contract.services.ContractApplicationService;
import de.kirchrath.andy.platform.api.ContractLookup;

@Component
public class ContractLookupProvider implements ContractLookup {

    private final ContractApplicationService applicationService;

    public ContractLookupProvider(ContractApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public boolean exists(UUID id) {
        return applicationService.exists(id);
    }
}
