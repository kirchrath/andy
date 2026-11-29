package de.kirchrath.andy.kafka.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import lombok.Builder;
import lombok.With;

/**
 * The state of one configured cluster: whether it is read ({@code enabled}, changed in the frontend) and how the last
 * poll went. The connection data stays in the configuration.
 */
@Builder(toBuilder = true)
public record Cluster(
        @With @Id UUID id,
        String name,
        boolean enabled,
        ClusterStatus status,
        int failures,
        String lastError,
        OffsetDateTime lastPolledDate,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<Cluster> {
}
