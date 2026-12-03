package de.kirchrath.andy.contract.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.contract.data.entity.CoreContractProjection;

public interface CoreContractProjectionRepository extends CrudRepository<CoreContractProjection, UUID> {

    Optional<CoreContractProjection> findByCoreContractId(UUID coreContractId);
}
