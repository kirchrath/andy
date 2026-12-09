package de.kirchrath.andy.notification.services;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.notification.converter.NotificationMapper;
import de.kirchrath.andy.notification.data.entity.Notification;
import de.kirchrath.andy.notification.data.repository.NotificationRepository;
import de.kirchrath.andy.notification.dto.NotificationListDto;
import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.NotificationKind;

/** The notifications of the tenant of the context; a member only sees their own. */
@Service
@Transactional
public class NotificationDomainService {

    /** The newest first. */
    private static final Sort LIST_ORDER = Sort.by(Sort.Order.desc("createdDate"), Sort.Order.asc("id"));

    private final NotificationRepository repository;
    private final NotificationMapper mapper;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher eventPublisher;

    public NotificationDomainService(NotificationRepository repository, NotificationMapper mapper,
            CurrentUser currentUser, ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.mapper = mapper;
        this.currentUser = currentUser;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public NotificationListDto list() {
        var recipient = currentUser.id().orElseThrow(() -> new IllegalStateException("Notifications need a signed-in user"));
        return new NotificationListDto(repository.findByRecipient(recipient, LIST_ORDER).stream().map(mapper::toDto).toList());
    }

    public void raise(String recipient, NotificationKind kind, UUID subjectId, String text) {
        if (repository.existsByRecipientAndKindAndSubjectId(recipient, kind, subjectId)) {
            return;
        }
        repository.save(Notification.builder().recipient(recipient).kind(kind).subjectId(subjectId).text(text).build());
        eventPublisher.publishEvent(new NotificationChangedEvent());
        eventPublisher.publishEvent(new NotificationRaisedEvent(recipient, kind, text));
    }

    public void resolve(NotificationKind kind, UUID subjectId) {
        var open = repository.findByKindAndSubjectId(kind, subjectId);
        if (open.isEmpty()) {
            return;
        }
        repository.deleteAll(open);
        eventPublisher.publishEvent(new NotificationChangedEvent());
    }
}
