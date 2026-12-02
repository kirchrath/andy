package de.kirchrath.andy.core.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.core.data.entity.ShoppingItemElement;

public interface ShoppingItemElementRepository extends CrudRepository<ShoppingItemElement, UUID> {

    Optional<ShoppingItemElement> findByOutboundEventId(UUID outboundEventId);
}
