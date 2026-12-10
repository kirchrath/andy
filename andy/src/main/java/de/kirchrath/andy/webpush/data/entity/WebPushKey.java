package de.kirchrath.andy.webpush.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.Builder;
import lombok.With;

/** The VAPID key pair of the tenant, made when it was first needed; {@code privateKey} is encrypted with the key of the tenant. */
@Builder(toBuilder = true)
public record WebPushKey(
        @With @Id UUID id,
        String publicKey,
        String privateKey,
        @Version Long version) implements EntityWithId<WebPushKey> {

    @Override
    public String toString() {
        return "WebPushKey[id=" + id + "]";
    }
}
