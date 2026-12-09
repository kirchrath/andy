package de.kirchrath.andy.document.data.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.document.data.entity.Document;
import de.kirchrath.andy.document.data.entity.DocumentOwnerType;

public interface DocumentRepository extends ListCrudRepository<Document, UUID> {

    List<Document> findByOwnerTypeAndOwnerId(DocumentOwnerType ownerType, UUID ownerId, Sort sort);

    void deleteByOwnerTypeAndOwnerId(DocumentOwnerType ownerType, UUID ownerId);

    boolean existsByOwnerTypeAndOwnerIdAndFileNameAndSize(DocumentOwnerType ownerType, UUID ownerId, String fileName, long size);

    void deleteByOwnerTypeAndCreatedDateBefore(DocumentOwnerType ownerType, OffsetDateTime before);
}
