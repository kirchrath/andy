package de.kirchrath.andy.contract.services;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import de.kirchrath.andy.contract.dto.LifeAreaDto;
import de.kirchrath.andy.contract.dto.ContractDto;
import de.kirchrath.andy.contract.dto.ContractListDto;
import de.kirchrath.andy.contract.dto.ContractStatusDto;
import de.kirchrath.andy.contract.dto.ContractUpdateDto;

@Service
public class ContractApplicationService {

    private final ContractDomainService contractDomainService;

    public ContractApplicationService(ContractDomainService contractDomainService) {
        this.contractDomainService = contractDomainService;
    }

    public ContractListDto listContracts(
            ContractStatusDto status, List<LifeAreaDto> areas, UUID project, String tag, Pageable pageable) {
        return contractDomainService.listContracts(status, areas, project, tag, pageable);
    }

    public List<String> listTags(List<LifeAreaDto> areas) {
        return contractDomainService.listTags(areas);
    }

    public ContractListDto listContractsWithDeadlineInRange(OffsetDateTime from, OffsetDateTime to, List<LifeAreaDto> areas, UUID project) {
        return contractDomainService.listContractsWithDeadlineInRange(from, to, areas, project);
    }

    public ContractDto getContract(UUID id) {
        return contractDomainService.getContract(id);
    }

    public ContractDto updateContract(UUID id, ContractUpdateDto update) {
        return contractDomainService.updateContract(id, update);
    }

    public ContractDto endContract(UUID id) {
        return contractDomainService.endContract(id);
    }

    public ContractDto cancelContract(UUID id) {
        return contractDomainService.cancelContract(id);
    }

    public ContractDto reactivateContract(UUID id) {
        return contractDomainService.reactivateContract(id);
    }
}
