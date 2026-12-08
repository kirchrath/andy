package de.kirchrath.andy.invoice.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/** The open invoices first (due soonest, those without a due date last), then the others (newest first). */
public record InvoiceListDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<InvoiceDto> items) {
}
