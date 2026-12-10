package de.kirchrath.andy.target.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.shopping.api.ShoppingItemEventDto;
import de.kirchrath.andy.task.api.TaskEventDto;

@Service
public class TargetSyncApplicationService {

    private final TargetSyncDomainService domainService;

    public TargetSyncApplicationService(TargetSyncDomainService domainService) {
        this.domainService = domainService;
    }

    public void collect(TaskEventDto event) {
        domainService.collect(event);
    }

    public void collect(AppointmentEventDto event) {
        domainService.collect(event);
    }

    public void collect(NoteEventDto event) {
        domainService.collect(event);
    }

    public void collect(ShoppingItemEventDto event) {
        domainService.collect(event);
    }

    public void send() {
        domainService.send();
    }
}
