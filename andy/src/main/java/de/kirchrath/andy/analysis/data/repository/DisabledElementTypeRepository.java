package de.kirchrath.andy.analysis.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.analysis.data.entity.DisabledElementType;
import de.kirchrath.andy.analysis.data.entity.ElementType;

public interface DisabledElementTypeRepository extends ListCrudRepository<DisabledElementType, UUID> {

    Optional<DisabledElementType> findByType(ElementType type);
}
