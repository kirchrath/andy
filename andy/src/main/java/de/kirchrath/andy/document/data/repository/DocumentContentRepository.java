package de.kirchrath.andy.document.data.repository;

import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.document.data.entity.DocumentContent;

public interface DocumentContentRepository extends ListCrudRepository<DocumentContent, UUID> {
}
