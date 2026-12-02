package de.kirchrath.andy.shopping.data.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import lombok.Builder;
import lombok.With;

@Builder(toBuilder = true)
public record ShoppingItem(
        @With @Id UUID id,
        ShoppingItemSource source,
        UUID sourceId,
        LifeArea area,
        UUID projectId,
        String name,
        BigDecimal quantity,
        String unit,
        String category,
        String note,
        ShoppingItemStatus status,
        OffsetDateTime boughtDate,
        boolean edited,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<ShoppingItem> {
}
