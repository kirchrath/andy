package de.kirchrath.andy.invoice.data.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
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

/**
 * An invoice of the tenant. {@code triggeredBy} is the member the task to pay belongs to; {@code edited} marks an invoice a member
 * changed; {@code contractId} is the contract it belongs to, if any.
 */
@Builder(toBuilder = true)
public record Invoice(
        @With @Id UUID id,
        String sender,
        String invoiceNumber,
        BigDecimal amount,
        String currency,
        LocalDate invoiceDate,
        LocalDate dueDate,
        UUID contractId,
        InvoiceStatus status,
        LocalDate paidDate,
        String triggeredBy,
        boolean edited,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<Invoice> {
}
