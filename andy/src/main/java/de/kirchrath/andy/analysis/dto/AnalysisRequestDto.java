package de.kirchrath.andy.analysis.dto;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import de.kirchrath.andy.platform.api.ProjectOptionDto;

/**
 * What a worker needs to analyze an input: the text, the provider of the tenant with its decrypted key and the element types
 * to look for, the tags the tenant knows (as suggestions for the AI) and the project the member chose for the input (if any) or, without one, the projects the AI may choose from.
 */
public record AnalysisRequestDto(
        UUID inputId,
        String text,
        AiProviderTypeDto type,
        String baseUrl,
        String model,
        String apiKey,
        Set<ElementTypeDto> types,
        List<String> knownTags,
        UUID projectId,
        List<ProjectOptionDto> projects,
        de.kirchrath.andy.platform.api.ElementOriginDto origin,
        String triggeredBy) {

    @Override
    public String toString() {
        return "AnalysisRequestDto[inputId=" + inputId + ", type=" + type + ", model=" + model + ", types=" + types + "]";
    }
}
