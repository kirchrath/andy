package de.kirchrath.andy.contract.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.contract.data.entity.ContractTag;

public interface ContractTagRepository extends CrudRepository<ContractTag, UUID> {

    List<ContractTag> findByContractId(UUID contractId);

    List<ContractTag> findByContractIdIn(Collection<UUID> contractIds);

    List<ContractTag> findByTag(String tag);

    void deleteByContractId(UUID contractId);
}
