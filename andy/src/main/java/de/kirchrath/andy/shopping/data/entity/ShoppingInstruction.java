package de.kirchrath.andy.shopping.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.With;

/** An instruction of the analysis that was applied; a bookkeeping row, like the projections of the event consumers, without audit fields. */
public record ShoppingInstruction(@With @Id UUID id, @Version Long version) implements EntityWithId<ShoppingInstruction> {
}
