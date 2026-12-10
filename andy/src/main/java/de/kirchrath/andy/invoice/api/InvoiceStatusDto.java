package de.kirchrath.andy.invoice.api;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum InvoiceStatusDto {
    OPEN,
    PAID,
    CANCELLED
}
