package de.kirchrath.andy.notification.services;

import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.notification.dto.NotificationListDto;
import de.kirchrath.andy.platform.api.NotificationKind;

@Service
public class NotificationApplicationService {

    private final NotificationDomainService domainService;

    public NotificationApplicationService(NotificationDomainService domainService) {
        this.domainService = domainService;
    }

    public NotificationListDto list() {
        return domainService.list();
    }

    public void raise(String recipient, NotificationKind kind, UUID subjectId, String text) {
        domainService.raise(recipient, kind, subjectId, text);
    }

    public void resolve(NotificationKind kind, UUID subjectId) {
        domainService.resolve(kind, subjectId);
    }
}
