package de.kirchrath.andy.source.data.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.source.data.entity.SourceElement;

public interface SourceElementRepository extends ListCrudRepository<SourceElement, UUID> {

    List<SourceElement> findBySourceIdAndHref(UUID sourceId, String href);
}
