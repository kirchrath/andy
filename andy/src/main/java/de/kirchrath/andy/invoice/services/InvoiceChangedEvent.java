package de.kirchrath.andy.invoice.services;

import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.platform.api.ElementTaskEventDto;

/** Raised inside the transaction after an invoice was created, changed or removed; sent to the event bus and the clients after the commit. */
public record InvoiceChangedEvent(InvoiceEventDto invoice, ElementTaskEventDto task) {
}
