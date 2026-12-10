package de.kirchrath.andy.document.services;

import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.document.config.DocumentProperties;
import de.kirchrath.andy.document.converter.DocumentConverter;
import de.kirchrath.andy.document.converter.DocumentMapper;
import de.kirchrath.andy.document.data.entity.DocumentContent;
import de.kirchrath.andy.document.data.repository.DocumentContentRepository;
import de.kirchrath.andy.document.data.repository.DocumentRepository;
import de.kirchrath.andy.document.dto.DocumentDto;
import de.kirchrath.andy.document.dto.DocumentFileDto;
import de.kirchrath.andy.document.dto.DocumentListDto;
import de.kirchrath.andy.document.dto.DocumentOwnerTypeDto;
import de.kirchrath.andy.document.exception.DocumentNotFoundException;
import de.kirchrath.andy.document.exception.DocumentTooLargeException;
import de.kirchrath.andy.document.exception.InvalidDocumentException;
import de.kirchrath.andy.document.data.entity.DocumentOwnerType;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TimeProvider;
import de.kirchrath.andy.platform.api.TenantLimits;

/** The files of the tenant of the context, stored in the database. */
@Service
@Transactional
public class DocumentDomainService {

    private static final Sort OLDEST_FIRST = Sort.by(Sort.Order.asc("createdDate"), Sort.Order.asc("id"));

    private final DocumentRepository repository;
    private final DocumentContentRepository contentRepository;
    private final DocumentConverter converter;
    private final DocumentMapper mapper;
    private final DocumentProperties properties;
    private final TenantLimits limits;
    private final TenantContext tenantContext;
    private final TimeProvider timeProvider;

    public DocumentDomainService(DocumentRepository repository, DocumentContentRepository contentRepository,
            DocumentConverter converter, DocumentMapper mapper, DocumentProperties properties, TenantLimits limits,
            TenantContext tenantContext, TimeProvider timeProvider) {
        this.repository = repository;
        this.contentRepository = contentRepository;
        this.converter = converter;
        this.mapper = mapper;
        this.properties = properties;
        this.limits = limits;
        this.tenantContext = tenantContext;
        this.timeProvider = timeProvider;
    }

    public DocumentDto addDocument(DocumentOwnerTypeDto ownerType, UUID ownerId, String fileName, String contentType,
            byte[] content) {
        if (content.length == 0) {
            throw new InvalidDocumentException("The file is empty");
        }
        var limit = limit();
        if (content.length > limit) {
            throw new DocumentTooLargeException(content.length, limit);
        }
        var saved = repository.save(converter.toNewDocument(ownerType, ownerId, fileName, contentType, content.length));
        contentRepository.save(new DocumentContent(saved.id(), content, null));
        return converter.toDto(saved);
    }

    /** Keeps a PDF of an email for the input; an empty or too large file and one that is already kept are ignored. */
    public void addInputAttachment(UUID inputId, String fileName, byte[] content) {
        if (content.length == 0 || content.length > limit()
                || repository.existsByOwnerTypeAndOwnerIdAndFileNameAndSize(DocumentOwnerType.INPUT, inputId, fileName, content.length)) {
            return;
        }
        var saved = repository.save(converter.toNewInputDocument(inputId, fileName, content.length));
        contentRepository.save(new DocumentContent(saved.id(), content, null));
    }

    /** The files of the input belong to the invoice or contract that came out of it. */
    public void adoptInputAttachments(UUID inputId, DocumentOwnerTypeDto ownerType, UUID ownerId) {
        var owner = mapper.toEntity(ownerType);
        repository.findByOwnerTypeAndOwnerId(DocumentOwnerType.INPUT, inputId, OLDEST_FIRST)
                .forEach(document -> repository.save(document.toBuilder().ownerType(owner).ownerId(ownerId).build()));
    }

    /** Removes the files of emails that waited longer than the retention for an invoice or contract. */
    public void removeExpiredInputAttachments() {
        repository.deleteByOwnerTypeAndCreatedDateBefore(DocumentOwnerType.INPUT,
                timeProvider.now().minus(properties.stagingRetention()));
    }

    /** What the operator set for the tenant, otherwise the default of the service. */
    public long maxSize() {
        return limit();
    }

    private long limit() {
        return limits.maxFileSizeBytes(tenantContext.current().orElseThrow()).orElse(properties.maxSize().toBytes());
    }

    @Transactional(readOnly = true)
    public DocumentListDto listDocuments(DocumentOwnerTypeDto ownerType, UUID ownerId) {
        return new DocumentListDto(repository.findByOwnerTypeAndOwnerId(mapper.toEntity(ownerType), ownerId, OLDEST_FIRST)
                .stream().map(converter::toDto).toList());
    }

    @Transactional(readOnly = true)
    public DocumentFileDto getFile(UUID id) {
        Supplier<DocumentNotFoundException> notFound = () -> new DocumentNotFoundException(id);
        var document = repository.findById(id).orElseThrow(notFound);
        var content = contentRepository.findById(id).orElseThrow(notFound);
        return new DocumentFileDto(document.fileName(), document.contentType(), content.content());
    }

    /** Removes the files of an owner that no longer exists. */
    public void deleteDocumentsOf(DocumentOwnerTypeDto ownerType, UUID ownerId) {
        repository.deleteByOwnerTypeAndOwnerId(mapper.toEntity(ownerType), ownerId);
    }

    public void deleteDocument(UUID id) {
        repository.delete(repository.findById(id).orElseThrow(() -> new DocumentNotFoundException(id)));
    }
}
