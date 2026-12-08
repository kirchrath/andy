package de.kirchrath.andy.document.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.With;

/** The bytes of a document (same id), kept apart so that lists of documents do not load them; no audit fields. */
public record DocumentContent(@With @Id UUID id, byte[] content, @Version Long version) implements EntityWithId<DocumentContent> {

    @Override
    public String toString() {
        return "DocumentContent[id=" + id + ", size=" + content.length + "]";
    }
}
