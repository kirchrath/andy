package de.kirchrath.andy.mail.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.mail.data.entity.Mailbox;

public interface MailboxRepository extends CrudRepository<Mailbox, UUID> {

    Optional<Mailbox> findByAccount(String account);
}
