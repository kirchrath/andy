package de.kirchrath.andy.document.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(enumAsRef = true)
public enum DocumentOwnerTypeDto {
    CONTRACT,
    INVOICE
}
