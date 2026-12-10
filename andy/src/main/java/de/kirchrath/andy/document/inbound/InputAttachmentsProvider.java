package de.kirchrath.andy.document.inbound;

import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.document.services.DocumentApplicationService;
import de.kirchrath.andy.platform.api.InputAttachments;

@Component
public class InputAttachmentsProvider implements InputAttachments {

    private final DocumentApplicationService applicationService;

    public InputAttachmentsProvider(DocumentApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public long maxSize() {
        return applicationService.maxSize();
    }

    @Override
    public void add(UUID inputId, String fileName, byte[] content) {
        applicationService.addInputAttachment(inputId, fileName, content);
    }
}
