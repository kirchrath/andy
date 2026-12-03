package de.kirchrath.andy.invoice.data.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Transient;
import org.springframework.data.annotation.Version;

import lombok.Builder;
import lombok.With;

@Builder(toBuilder = true)
public record Invoice(
        @With @Id UUID id,
        InvoiceSource source,
        UUID sourceId,
        LifeArea area,
        UUID projectId,
        OriginSource originSource,
        String originFrom,
        String originSubject,
        String issuer,
        String invoiceNumber,
        BigDecimal amount,
        String currency,
        String description,
        OffsetDateTime dueDate,
        InvoiceStatus status,
        OffsetDateTime paidDate,
        boolean edited,
        @Transient List<String> tags,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<Invoice> {
}
