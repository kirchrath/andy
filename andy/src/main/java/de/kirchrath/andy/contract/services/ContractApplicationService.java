package de.kirchrath.andy.contract.services;

import de.kirchrath.andy.contract.api.ContractEventDto;
import java.util.List;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.analysis.api.AnalysisContractEventDto;
import de.kirchrath.andy.contract.dto.ContractContentDto;
import de.kirchrath.andy.contract.dto.ContractDto;
import de.kirchrath.andy.contract.dto.ContractListDto;
import de.kirchrath.andy.contract.dto.ContractUpdateDto;

@Service
public class ContractApplicationService {

    private final ContractDomainService domainService;

    public ContractApplicationService(ContractDomainService domainService) {
        this.domainService = domainService;
    }

    public ContractListDto listContracts() {
        return domainService.listContracts();
    }

    public boolean exists(UUID id) {
        return domainService.exists(id);
    }

    public ContractDto getContract(UUID id) {
        return domainService.getContract(id);
    }

    public ContractDto createContract(ContractContentDto content) {
        return domainService.createContract(content);
    }

    public void createFromAnalysis(AnalysisContractEventDto event) {
        domainService.createFromAnalysis(event);
    }

    public ContractDto updateContract(UUID id, ContractUpdateDto update) {
        return domainService.updateContract(id, update);
    }

    public ContractDto terminateContract(UUID id, LocalDate endDate) {
        return domainService.terminateContract(id, endDate);
    }

    public ContractDto reactivateContract(UUID id) {
        return domainService.reactivateContract(id);
    }

    public void refreshTasks() {
        domainService.refreshTasks();
    }

    public void deleteContract(UUID id) {
        domainService.deleteContract(id);
    }

    public List<ContractEventDto> events() {
        return domainService.events();
    }
}
