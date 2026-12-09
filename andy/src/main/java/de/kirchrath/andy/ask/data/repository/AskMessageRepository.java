package de.kirchrath.andy.ask.data.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.ask.data.entity.AskMessage;

public interface AskMessageRepository extends ListCrudRepository<AskMessage, UUID> {

    List<AskMessage> findByConversationIdOrderByCreatedDateAscIdAsc(UUID conversationId);
}
