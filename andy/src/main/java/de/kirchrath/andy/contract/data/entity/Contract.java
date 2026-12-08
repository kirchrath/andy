package de.kirchrath.andy.contract.data.entity;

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
 * A contract of the tenant. The term runs from {@code startDate} for {@code durationMonths} and renews itself for the same
 * duration; {@code cancellationDate} is a date a member set for the next cancellation (used while it is ahead).
 * {@code triggeredBy} is the member the task to cancel belongs to; {@code edited} marks a contract a member changed.
 */
@Builder(toBuilder = true)
public record Contract(
        @With @Id UUID id,
        String provider,
        String title,
        String contractNumber,
        LocalDate startDate,
        Integer durationMonths,
        Integer noticeAmount,
        NoticeUnit noticeUnit,
        BigDecimal costAmount,
        String costCurrency,
        ContractInterval costInterval,
        LocalDate cancellationDate,
        int leadWeeks,
        ContractStatus status,
        LocalDate endDate,
        String triggeredBy,
        boolean edited,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<Contract> {
}
