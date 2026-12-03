package de.kirchrath.andy.invoice.services;

import de.kirchrath.andy.invoice.dto.InvoiceEventDto;

/** Published within the transaction after a invoice was created or changed; sent to Kafka and clients after commit. */
public record InvoiceChangedEvent(InvoiceEventDto invoice) {
}
