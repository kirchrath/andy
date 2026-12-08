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

    public DocumentDomainService(DocumentRepository repository, DocumentContentRepository contentRepository,
            DocumentConverter converter, DocumentMapper mapper, DocumentProperties properties) {
        this.repository = repository;
        this.contentRepository = contentRepository;
        this.converter = converter;
        this.mapper = mapper;
        this.properties = properties;
    }

    public DocumentDto addDocument(DocumentOwnerTypeDto ownerType, UUID ownerId, String fileName, String contentType,
            byte[] content) {
        if (content.length == 0) {
            throw new InvalidDocumentException("The file is empty");
        }
        if (content.length > properties.maxSize().toBytes()) {
            throw new DocumentTooLargeException(content.length, properties.maxSize().toBytes());
        }
        var saved = repository.save(converter.toNewDocument(ownerType, ownerId, fileName, contentType, content.length));
        contentRepository.save(new DocumentContent(saved.id(), content, null));
        return converter.toDto(saved);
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
