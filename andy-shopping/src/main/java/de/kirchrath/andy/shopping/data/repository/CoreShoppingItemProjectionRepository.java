package de.kirchrath.andy.shopping.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.shopping.data.entity.CoreShoppingItemProjection;

public interface CoreShoppingItemProjectionRepository extends CrudRepository<CoreShoppingItemProjection, UUID> {

    Optional<CoreShoppingItemProjection> findByCoreShoppingItemId(UUID coreShoppingItemId);
}
