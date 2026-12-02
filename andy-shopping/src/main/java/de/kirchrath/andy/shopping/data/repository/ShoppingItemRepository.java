package de.kirchrath.andy.shopping.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.shopping.data.entity.LifeArea;
import de.kirchrath.andy.shopping.data.entity.ShoppingItem;
import de.kirchrath.andy.shopping.data.entity.ShoppingItemSource;
import de.kirchrath.andy.shopping.data.entity.ShoppingItemStatus;

public interface ShoppingItemRepository extends CrudRepository<ShoppingItem, UUID> {

    Optional<ShoppingItem> findBySourceAndSourceId(ShoppingItemSource source, UUID sourceId);

    List<ShoppingItem> findByProjectId(UUID projectId);

    List<ShoppingItem> findByAreaInAndStatusNot(Collection<LifeArea> areas, ShoppingItemStatus status);

    List<ShoppingItem> findByAreaInAndStatus(Collection<LifeArea> areas, ShoppingItemStatus status);

    /** The open items of the area; the merge of a recognized item looks for its twin among them. */
    List<ShoppingItem> findByAreaAndStatus(LifeArea area, ShoppingItemStatus status);
}
