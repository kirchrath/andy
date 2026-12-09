package de.kirchrath.andy.ask.data.repository;

import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.ask.data.entity.AskItem;

public interface AskItemRepository extends CrudRepository<AskItem, UUID> {
}
