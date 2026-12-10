package de.kirchrath.andy.document.converter;

import java.util.UUID;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.document.data.entity.Document;
import de.kirchrath.andy.document.data.entity.DocumentOwnerType;
import de.kirchrath.andy.document.dto.DocumentDto;
import de.kirchrath.andy.document.dto.DocumentOwnerTypeDto;

@Component
public class DocumentConverter {

    private static final int MAX_NAME = 255;
    private static final int MAX_TYPE = 200;
    private static final String DEFAULT_NAME = "document";
    private static final String DEFAULT_TYPE = "application/octet-stream";

    private final DocumentMapper mapper;

    public DocumentConverter(DocumentMapper mapper) {
        this.mapper = mapper;
    }

    public Document toNewDocument(DocumentOwnerTypeDto ownerType, UUID ownerId, String fileName, String contentType, long size) {
        return Document.builder().id(UUID.randomUUID()).ownerType(mapper.toEntity(ownerType)).ownerId(ownerId)
                .fileName(nameOf(fileName)).contentType(typeOf(contentType)).size(size).build();
    }

    /** A PDF of an email that waits for the analysis of the input. */
    public Document toNewInputDocument(UUID inputId, String fileName, long size) {
        return Document.builder().id(UUID.randomUUID()).ownerType(DocumentOwnerType.INPUT).ownerId(inputId)
                .fileName(nameOf(fileName)).contentType("application/pdf").size(size).build();
    }

    public DocumentDto toDto(Document document) {
        return mapper.toDto(document);
    }

    /** Only the name without a path, at most 255 characters; a missing name is "document". */
    static String nameOf(String fileName) {
        var name = fileName == null ? "" : fileName.substring(Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\')) + 1).strip();
        return name.isEmpty() ? DEFAULT_NAME : name.substring(0, Math.min(name.length(), MAX_NAME));
    }

    static String typeOf(String contentType) {
        return contentType == null || contentType.isBlank() ? DEFAULT_TYPE
                : contentType.strip().substring(0, Math.min(contentType.strip().length(), MAX_TYPE));
    }
}
