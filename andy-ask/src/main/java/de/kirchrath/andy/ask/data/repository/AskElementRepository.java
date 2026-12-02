package de.kirchrath.andy.ask.data.repository;

import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.ask.data.entity.AskElement;

public interface AskElementRepository extends CrudRepository<AskElement, UUID> {
}
