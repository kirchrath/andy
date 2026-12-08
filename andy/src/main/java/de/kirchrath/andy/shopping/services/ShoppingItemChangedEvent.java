package de.kirchrath.andy.shopping.services;

import de.kirchrath.andy.shopping.api.ShoppingItemEventDto;

/** Raised inside the transaction after an item was created, changed or removed; sent to the event bus and the clients after the commit. */
public record ShoppingItemChangedEvent(ShoppingItemEventDto item) {
}
