package de.kirchrath.andy.analysis.dto;

import java.util.Set;
import java.util.UUID;

/**
 * What a worker needs to analyze an input: the text, the provider of the tenant with its decrypted key and the element types
 * to look for.
 */
public record AnalysisRequestDto(
        UUID inputId,
        String text,
        AiProviderTypeDto type,
        String baseUrl,
        String model,
        String apiKey,
        Set<ElementTypeDto> types) {

    @Override
    public String toString() {
        return "AnalysisRequestDto[inputId=" + inputId + ", type=" + type + ", model=" + model + ", types=" + types + "]";
    }
}
