package de.kirchrath.andy.target.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;

import lombok.With;

import de.kirchrath.andy.platform.api.EntityWithId;

/**
 * An open item of the shopping list ({@code content} is the neutral element as JSON, at {@code itemVersion} of the item); it is
 * kept until the item is checked or deleted. Like the projections of the other modules it has no audit fields.
 */
public record TargetShoppingItem(
        @With @Id UUID id,
        long itemVersion,
        String content,
        @Version Long version) implements EntityWithId<TargetShoppingItem> {
}
