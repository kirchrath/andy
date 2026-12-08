package de.kirchrath.andy.notification.data.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.notification.data.entity.Notification;
import de.kirchrath.andy.platform.api.NotificationKind;

public interface NotificationRepository extends ListCrudRepository<Notification, UUID> {

    List<Notification> findByRecipient(String recipient, Sort sort);

    boolean existsByRecipientAndKindAndSubjectId(String recipient, NotificationKind kind, UUID subjectId);

    List<Notification> findByKindAndSubjectId(NotificationKind kind, UUID subjectId);
}
