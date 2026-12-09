package de.kirchrath.andy.analysis.data.entity;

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
 * The AI provider that analyzes all inputs of the tenant; at most one per tenant. {@code baseUrl} is the address of the
 * API (the default address of the type if empty), {@code apiKey} the API key encrypted with the data key of the tenant.
 * {@code askMaxToolCalls} and {@code askMaxResults} limit the questions to Andy.
 */
@Builder(toBuilder = true)
public record AiSetting(
        @With @Id UUID id,
        AiProviderType type,
        String baseUrl,
        String model,
        String apiKey,
        int askMaxToolCalls,
        int askMaxResults,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<AiSetting> {

    public static final int DEFAULT_ASK_MAX_TOOL_CALLS = 6;
    public static final int DEFAULT_ASK_MAX_RESULTS = 20;
}
