package de.kirchrath.andy.core.data.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import lombok.With;

public record ShoppingItemElement(
        @With @Id UUID id,
        UUID outboundEventId,
        String name,
        BigDecimal quantity,
        String unit,
        String category,
        String note,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<ShoppingItemElement> {
}
