package de.kirchrath.andy.contract.converter;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.contract.data.entity.LifeArea;
import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.ContractSource;
import de.kirchrath.andy.contract.data.entity.ContractStatus;
import de.kirchrath.andy.contract.dto.LifeAreaDto;
import de.kirchrath.andy.contract.dto.ContractDto;
import de.kirchrath.andy.contract.dto.ContractEventDto;
import de.kirchrath.andy.contract.dto.ContractListItemDto;
import de.kirchrath.andy.contract.dto.ContractStatusDto;
import de.kirchrath.andy.contract.dto.ContractUpdateDto;
import de.kirchrath.andy.contract.dto.core.ContractEventDataDto;

@Component
public class ContractConverter {

    private final ContractMapper contractMapper;

    public ContractConverter(ContractMapper contractMapper) {
        this.contractMapper = contractMapper;
    }

    /** A new, unedited and open contract from an contract event of andy-core. */
    public Contract fromCore(de.kirchrath.andy.contract.dto.core.ContractEventDto event, UUID projectId) {
        var origin = event.getOrigin();
        return applyCore(Contract.builder()
                .source(ContractSource.CORE)
                .sourceId(event.getId())
                .originSource(origin == null ? null : contractMapper.toEntity(origin.getSource()))
                .originFrom(origin == null ? null : origin.getFrom())
                .originSubject(origin == null ? null : origin.getSubject())
                .area(contractMapper.toEntity(event.getArea()))
                .status(ContractStatus.ACTIVE)
                .edited(false)
                .build(), event, projectId);
    }

    /** The data of a newer contract event of andy-core; status, origin and audit stay. */
    public Contract applyCore(Contract contract, de.kirchrath.andy.contract.dto.core.ContractEventDto event, UUID projectId) {
        ContractEventDataDto data = event.getData();
        return contract.toBuilder()
                .counterparty(data.getCounterparty())
                .title(data.getTitle())
                .startDate(data.getStartDate())
                .endDate(data.getEndDate())
                .cancellationDeadline(data.getCancellationDeadline())
                .description(data.getDescription())
                .projectId(projectId)
                .build();
    }

    /** The data edited by the user; the contract counts as edited from now on. */
    public Contract applyUpdate(Contract contract, ContractUpdateDto update) {
        return contract.toBuilder()
                .counterparty(update.counterparty())
                .title(update.title())
                .startDate(update.startDate())
                .endDate(update.endDate())
                .cancellationDeadline(update.cancellationDeadline())
                .description(update.description())
                .projectId(update.projectId())
                .edited(true)
                .build();
    }

    public ContractDto toDto(Contract contract) {
        return contractMapper.toDto(contract);
    }

    public ContractEventDto toEventDto(Contract contract) {
        return contractMapper.toEventDto(contract);
    }

    public ContractListItemDto toListItemDto(Contract contract) {
        return contractMapper.toListItemDto(contract);
    }

    public ContractStatus toEntity(ContractStatusDto status) {
        return contractMapper.toEntity(status);
    }

    /** The given areas, or all areas without any. */
    public Set<LifeArea> toAreas(List<LifeAreaDto> areas) {
        return areas.isEmpty()
                ? Set.of(LifeArea.values())
                : areas.stream().map(contractMapper::toEntity).collect(Collectors.toUnmodifiableSet());
    }
}
