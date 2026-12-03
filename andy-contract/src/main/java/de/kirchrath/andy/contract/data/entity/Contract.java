package de.kirchrath.andy.contract.data.entity;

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
public record Contract(
        @With @Id UUID id,
        ContractSource source,
        UUID sourceId,
        LifeArea area,
        UUID projectId,
        OriginSource originSource,
        String originFrom,
        String originSubject,
        String counterparty,
        String title,
        OffsetDateTime startDate,
        OffsetDateTime endDate,
        OffsetDateTime cancellationDeadline,
        String description,
        ContractStatus status,
        OffsetDateTime cancelledDate,
        boolean edited,
        @Transient List<String> tags,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<Contract> {
}
