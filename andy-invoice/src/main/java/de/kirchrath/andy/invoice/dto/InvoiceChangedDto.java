package de.kirchrath.andy.invoice.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

public record InvoiceChangedDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id) {
}
