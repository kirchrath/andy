package de.kirchrath.andy.document.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/** The files of an owner, the oldest first. */
public record DocumentListDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<DocumentDto> items) {
}
