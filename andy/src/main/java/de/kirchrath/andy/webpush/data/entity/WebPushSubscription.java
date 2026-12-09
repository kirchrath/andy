package de.kirchrath.andy.webpush.data.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.Builder;
import lombok.With;

/** A browser of a member that takes pushed notifications; {@code p256dh} and {@code auth} are its keys for the encryption. */
@Builder(toBuilder = true)
public record WebPushSubscription(
        @With @Id UUID id,
        String owner,
        String endpoint,
        String p256dh,
        String auth,
        @CreatedDate OffsetDateTime createdDate,
        @Version Long version) implements EntityWithId<WebPushSubscription> {

    @Override
    public String toString() {
        return "WebPushSubscription[id=" + id + ", owner=" + owner + "]";
    }
}
