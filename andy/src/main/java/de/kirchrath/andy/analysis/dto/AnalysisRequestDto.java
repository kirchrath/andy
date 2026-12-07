package de.kirchrath.andy.analysis.dto;

import java.util.UUID;

/** What a worker needs to analyze an input: the text and the provider of the tenant with its decrypted key. */
public record AnalysisRequestDto(
        UUID inputId,
        String text,
        AiProviderTypeDto type,
        String baseUrl,
        String model,
        String apiKey) {

    @Override
    public String toString() {
        return "AnalysisRequestDto[inputId=" + inputId + ", type=" + type + ", model=" + model + "]";
    }
}
