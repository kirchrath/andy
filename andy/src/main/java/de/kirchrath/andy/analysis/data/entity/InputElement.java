package de.kirchrath.andy.analysis.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;

import de.kirchrath.andy.platform.api.EntityWithId;
import lombok.Builder;
import lombok.With;

/** An element the analysis found in an input; {@code id} is the id of the element in its module, {@code position} keeps the order of the finding. */
@Builder(toBuilder = true)
public record InputElement(
        @With @Id UUID id,
        UUID inputId,
        ElementType type,
        String title,
        int position,
        @Version Long version) implements EntityWithId<InputElement> {
}
