package de.kirchrath.andy.target.data.repository;

import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.target.data.entity.TargetShoppingItem;

public interface TargetShoppingItemRepository extends ListCrudRepository<TargetShoppingItem, UUID> {
}
