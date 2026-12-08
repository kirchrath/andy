package de.kirchrath.andy.shopping.data.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.shopping.data.entity.ShoppingItem;

public interface ShoppingItemRepository extends ListCrudRepository<ShoppingItem, UUID> {

    Optional<ShoppingItem> findFirstByCheckedFalseAndTextKeyOrderByCreatedDate(String textKey);

    List<ShoppingItem> findByCheckedTrue();
}
