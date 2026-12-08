package de.kirchrath.andy.invoice.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** Signal to the clients that an invoice was created, changed or removed; they load the list via REST. */
public record InvoiceChangedDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id) {
}
