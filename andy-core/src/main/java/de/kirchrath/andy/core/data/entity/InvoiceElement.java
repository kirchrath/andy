package de.kirchrath.andy.core.data.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import lombok.With;

public record InvoiceElement(
        @With @Id UUID id,
        UUID outboundEventId,
        String issuer,
        String invoiceNumber,
        BigDecimal amount,
        String currency,
        OffsetDateTime dueDate,
        String description,
        List<String> tags,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<InvoiceElement> {
}
