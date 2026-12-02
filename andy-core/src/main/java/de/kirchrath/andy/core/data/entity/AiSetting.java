package de.kirchrath.andy.core.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;

import lombok.Builder;
import lombok.With;

/** The AI provider that analyzes the inputs of a life area in the local edition; the table is shared with the other services. */
@Table(schema = "andy_ai", name = "ai_setting")
@Builder(toBuilder = true)
public record AiSetting(
        @With @Id UUID id,
        LifeArea area,
        AiProviderType type,
        String baseUrl,
        String model,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<AiSetting> {
}
