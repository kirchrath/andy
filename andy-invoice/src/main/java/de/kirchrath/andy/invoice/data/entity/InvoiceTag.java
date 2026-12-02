package de.kirchrath.andy.invoice.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

import lombok.With;

/** One tag of a invoice; no audit fields and no optimistic lock, the tags of a invoice are always replaced as a whole. */
public record InvoiceTag(@With @Id UUID id, UUID invoiceId, String tag) implements EntityWithId<InvoiceTag> {
}
