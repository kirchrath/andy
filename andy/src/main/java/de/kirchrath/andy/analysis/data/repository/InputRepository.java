package de.kirchrath.andy.analysis.data.repository;

import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.analysis.data.entity.Input;

public interface InputRepository extends ListCrudRepository<Input, UUID>, PagingAndSortingRepository<Input, UUID> {
}
