package de.kirchrath.andy.document.services;

import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.document.dto.DocumentDto;
import de.kirchrath.andy.document.dto.DocumentFileDto;
import de.kirchrath.andy.document.dto.DocumentListDto;
import de.kirchrath.andy.document.dto.DocumentOwnerTypeDto;

@Service
public class DocumentApplicationService {

    private final DocumentDomainService domainService;

    public DocumentApplicationService(DocumentDomainService domainService) {
        this.domainService = domainService;
    }

    public DocumentDto addDocument(DocumentOwnerTypeDto ownerType, UUID ownerId, String fileName, String contentType,
            byte[] content) {
        return domainService.addDocument(ownerType, ownerId, fileName, contentType, content);
    }

    public DocumentListDto listDocuments(DocumentOwnerTypeDto ownerType, UUID ownerId) {
        return domainService.listDocuments(ownerType, ownerId);
    }

    public DocumentFileDto getFile(UUID id) {
        return domainService.getFile(id);
    }

    public void deleteDocument(UUID id) {
        domainService.deleteDocument(id);
    }

    public void deleteDocumentsOf(DocumentOwnerTypeDto ownerType, UUID ownerId) {
        domainService.deleteDocumentsOf(ownerType, ownerId);
    }

    public long maxSize() {
        return domainService.maxSize();
    }

    public void addInputAttachment(UUID inputId, String fileName, byte[] content) {
        domainService.addInputAttachment(inputId, fileName, content);
    }

    public void adoptInputAttachments(UUID inputId, DocumentOwnerTypeDto ownerType, UUID ownerId) {
        domainService.adoptInputAttachments(inputId, ownerType, ownerId);
    }

    public void removeExpiredInputAttachments() {
        domainService.removeExpiredInputAttachments();
    }
}
