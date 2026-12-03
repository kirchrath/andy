package de.kirchrath.andy.contract.converter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.contract.data.entity.LifeArea;
import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.OriginSource;
import de.kirchrath.andy.contract.data.entity.ContractStatus;
import de.kirchrath.andy.contract.dto.AuditDto;
import de.kirchrath.andy.contract.dto.ElementOriginDto;
import de.kirchrath.andy.contract.dto.LifeAreaDto;
import de.kirchrath.andy.contract.dto.ContractDataDto;
import de.kirchrath.andy.contract.dto.ContractDto;
import de.kirchrath.andy.contract.dto.ContractEventDto;
import de.kirchrath.andy.contract.dto.ContractListItemDto;
import de.kirchrath.andy.contract.dto.ContractStatusDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface ContractMapper {

    @Mapping(target = "origin", source = ".", conditionExpression = "java(contract.originSource() != null)")
    ContractDataDto toDataDto(Contract contract);

    AuditDto toAuditDto(Contract contract);

    @Mapping(target = "data", source = "contract")
    @Mapping(target = "audit", source = "contract")
    ContractDto toDto(Contract contract);

    @Mapping(target = "audit", source = "contract")
    @Mapping(target = "data", source = "contract")
    ContractEventDto toEventDto(Contract contract);

    ContractListItemDto toListItemDto(Contract contract);

    ContractStatus toEntity(ContractStatusDto status);

    LifeArea toEntity(LifeAreaDto area);

    LifeArea toEntity(de.kirchrath.andy.contract.dto.core.LifeAreaDto area);

    @Mapping(target = "source", source = "originSource")
    @Mapping(target = "from", source = "originFrom")
    @Mapping(target = "subject", source = "originSubject")
    ElementOriginDto toOriginDto(Contract contract);

    OriginSource toEntity(de.kirchrath.andy.contract.dto.core.InboundEventSourceDto source);
}
