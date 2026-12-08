package de.kirchrath.andy.analysis.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.analysis.dto.ElementTypeDto;
import de.kirchrath.andy.analysis.services.ElementTypeApplicationService;
import de.kirchrath.andy.platform.api.ElementKind;
import de.kirchrath.andy.platform.api.ElementTypes;

/** Lets the other modules ask which element types are on without depending on this module. */
@Component
public class ElementTypesProvider implements ElementTypes {

    private final ElementTypeApplicationService applicationService;

    public ElementTypesProvider(ElementTypeApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public boolean isEnabled(ElementKind kind) {
        return applicationService.isEnabled(ElementTypeDto.valueOf(kind.name()));
    }
}
