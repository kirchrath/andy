package de.kirchrath.andy.invoice.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

import lombok.With;

/**
 * Last processed version of a invoice from andy-core. {@code version} is the version of the core event, not an
 * optimistic lock: only events with a newer version are processed further.
 */
public record CoreInvoiceProjection(@With @Id UUID id, UUID coreInvoiceId, @With Long version)
        implements EntityWithId<CoreInvoiceProjection> {
}
