package de.kirchrath.andy.shopping.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

import lombok.With;

/**
 * Last processed version of a shoppingItem from andy-core. {@code version} is the version of the core event, not an
 * optimistic lock: only events with a newer version are processed further.
 */
public record CoreShoppingItemProjection(@With @Id UUID id, UUID coreShoppingItemId, @With Long version)
        implements EntityWithId<CoreShoppingItemProjection> {
}
