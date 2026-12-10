package de.kirchrath.andy.analysis.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.analysis.data.entity.InputElement;

public interface InputElementRepository extends ListCrudRepository<InputElement, UUID> {

    List<InputElement> findByInputIdInOrderByPosition(Collection<UUID> inputIds);

    void deleteByInputId(UUID inputId);
}
