package de.kirchrath.andy.shopping.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.Builder;
import lombok.With;

/** An item of the shopping list of the tenant; {@code textKey} is the text without case and extra spaces. */
@Builder(toBuilder = true)
public record ShoppingItem(
        @With @Id UUID id,
        String text,
        String textKey,
        int quantity,
        boolean checked,
        OffsetDateTime checkedDate,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<ShoppingItem> {
}
