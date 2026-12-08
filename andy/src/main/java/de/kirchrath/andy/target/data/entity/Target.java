package de.kirchrath.andy.target.data.entity;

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
 * A calendar or task list of a member ({@code owner}, the {@code sub}) that receives the elements of one {@code kind} the member
 * triggered. {@code url}, {@code username} and {@code password} are those of a CalDAV calendar; at Google there are none and the
 * refresh token takes the place of the password (empty until connected). {@code password} is encrypted with the data key of the
 * tenant, a {@code paused} target receives nothing.
 */
@Builder(toBuilder = true)
public record Target(
        @With @Id UUID id,
        String owner,
        TargetType type,
        TargetKind kind,
        String name,
        String url,
        String username,
        String password,
        boolean paused,
        @CreatedDate OffsetDateTime createdDate,
        @LastModifiedDate OffsetDateTime lastModifiedDate,
        @CreatedBy String createdBy,
        @LastModifiedBy String lastModifiedBy,
        @Version Long version) implements EntityWithId<Target> {

    @Override
    public String toString() {
        return "Target[id=" + id + ", kind=" + kind + ", name=" + name + "]";
    }
}
