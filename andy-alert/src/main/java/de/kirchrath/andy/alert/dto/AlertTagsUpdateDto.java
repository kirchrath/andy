package de.kirchrath.andy.alert.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** The tags of an alert (they are normalized); missing tags remove them. */
public record AlertTagsUpdateDto(@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 100) List<String> tags) {
}
