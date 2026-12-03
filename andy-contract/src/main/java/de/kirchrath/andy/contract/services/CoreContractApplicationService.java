package de.kirchrath.andy.contract.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.contract.dto.core.ContractEventDto;

@Service
public class CoreContractApplicationService {

    private final CoreContractDomainService coreContractDomainService;

    public CoreContractApplicationService(CoreContractDomainService coreContractDomainService) {
        this.coreContractDomainService = coreContractDomainService;
    }

    public void process(ContractEventDto event) {
        coreContractDomainService.process(event);
    }
}
