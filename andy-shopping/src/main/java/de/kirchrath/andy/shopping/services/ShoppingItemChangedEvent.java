package de.kirchrath.andy.shopping.services;

import de.kirchrath.andy.shopping.dto.ShoppingItemEventDto;

/** Published within the transaction after a shoppingItem was created or changed; sent to Kafka and clients after commit. */
public record ShoppingItemChangedEvent(ShoppingItemEventDto shoppingItem) {
}
