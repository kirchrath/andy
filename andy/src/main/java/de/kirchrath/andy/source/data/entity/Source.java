package de.kirchrath.andy.source.data.entity;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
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
 * A source of inputs that belongs to one member of the tenant ({@code owner}, the {@code sub}). A mail source has
 * {@code host}, {@code port} and {@code mailbox}, a calendar source its {@code url}. {@code password} is encrypted with the
 * data key of the tenant. The three exclusion lists (mail sources only) hold texts: a mail whose sender, subject or text contains one of them is skipped. {@code since} is the day from which the source is read the first time.
 */
@Builder(toBuilder = true)
public record Source(
        @With @Id UUID id,
        String owner,
        SourceType type,
        String name,
        String url,
        String host,
        Integer port,
        String username,
        String password,
        String mailbox,
        LocalDate since,
        List<String> excludedSenders,
        List<String> excludedSubjects,
        List<String> excludedTexts,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<Source> {

    public Source {
        excludedSenders = excludedSenders == null ? List.of() : excludedSenders;
        excludedSubjects = excludedSubjects == null ? List.of() : excludedSubjects;
        excludedTexts = excludedTexts == null ? List.of() : excludedTexts;
    }

    @Override
    public String toString() {
        return "Source[id=" + id + ", type=" + type + ", name=" + name + "]";
    }
}
