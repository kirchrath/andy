package de.kirchrath.andy.ask.data.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.ask.data.entity.AskConversation;

public interface AskConversationRepository extends ListCrudRepository<AskConversation, UUID> {

    List<AskConversation> findByOwner(String owner, Sort sort);

    Optional<AskConversation> findByIdAndOwner(UUID id, String owner);
}
