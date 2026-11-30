package de.kirchrath.andy.mail.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;

import lombok.Builder;
import lombok.With;

/** An IMAP account the user set up in the local edition; the password is a secret of the shell, not stored here. */
@Builder(toBuilder = true)
public record MailAccountSetting(
        @With @Id UUID id,
        String name,
        String username,
        String host,
        int port,
        String folder,
        LifeArea area,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @Version Long version) implements EntityWithId<MailAccountSetting> {
}
