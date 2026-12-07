package de.kirchrath.andy.analysis.dto;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

/** The order to a worker to analyze an input. */
public record AnalysisJobDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id) {
}
