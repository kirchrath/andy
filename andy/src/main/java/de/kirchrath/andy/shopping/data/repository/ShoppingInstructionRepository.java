package de.kirchrath.andy.shopping.data.repository;

import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.shopping.data.entity.ShoppingInstruction;

public interface ShoppingInstructionRepository extends ListCrudRepository<ShoppingInstruction, UUID> {
}
