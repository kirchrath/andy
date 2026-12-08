package de.kirchrath.andy.contract.data.repository;

import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.contract.data.entity.Contract;

public interface ContractRepository extends ListCrudRepository<Contract, UUID> {
}
