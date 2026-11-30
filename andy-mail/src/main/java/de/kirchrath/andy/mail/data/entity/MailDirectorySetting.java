package de.kirchrath.andy.mail.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import lombok.Builder;
import lombok.With;

/** A directory the user lets Andy watch for emails (text files), in the local edition. */
@Builder(toBuilder = true)
public record MailDirectorySetting(
        @With @Id UUID id,
        String name,
        String path,
        LifeArea area,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<MailDirectorySetting> {
}
