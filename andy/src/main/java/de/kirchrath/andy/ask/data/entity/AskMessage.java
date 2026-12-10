package de.kirchrath.andy.ask.data.entity;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.Builder;
import lombok.With;

/** A question or an answer of a conversation; {@code sources} are the ids of the items an answer rests on. */
@Builder(toBuilder = true)
public record AskMessage(
        @With @Id UUID id,
        UUID conversationId,
        AskRole role,
        String content,
        List<String> sources,
        @CreatedDate OffsetDateTime createdDate,
        @Version Long version) implements EntityWithId<AskMessage> {
}
