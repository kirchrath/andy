package de.kirchrath.andy.contract.converter;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import de.kirchrath.andy.contract.api.ContractIntervalDto;
import de.kirchrath.andy.contract.api.NoticeUnitDto;
import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.ContractInterval;
import de.kirchrath.andy.contract.data.entity.NoticeUnit;
import de.kirchrath.andy.platform.api.AuditDto;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface ContractMapper {

    AuditDto toAuditDto(Contract contract);

    NoticeUnitDto toDto(NoticeUnit unit);

    NoticeUnit toEntity(NoticeUnitDto unit);

    ContractIntervalDto toDto(ContractInterval interval);

    ContractInterval toEntity(ContractIntervalDto interval);
}
