package de.kirchrath.andy.ask.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.ask.dto.alert.AlertEventDto;
import de.kirchrath.andy.ask.dto.shopping.ShoppingItemEventDto;
import de.kirchrath.andy.ask.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.ask.dto.note.NoteEventDto;
import de.kirchrath.andy.ask.dto.project.ProjectEventDto;
import de.kirchrath.andy.ask.dto.task.TaskEventDto;

@Service
public class AskProjectionApplicationService {

    private final AskProjectionDomainService askProjectionDomainService;

    public AskProjectionApplicationService(AskProjectionDomainService askProjectionDomainService) {
        this.askProjectionDomainService = askProjectionDomainService;
    }

    public void process(TaskEventDto event) {
        askProjectionDomainService.process(event);
    }

    public void process(NoteEventDto event) {
        askProjectionDomainService.process(event);
    }

    public void process(AppointmentEventDto event) {
        askProjectionDomainService.process(event);
    }

    public void process(AlertEventDto event) {
        askProjectionDomainService.process(event);
    }

    public void process(ShoppingItemEventDto event) {
        askProjectionDomainService.process(event);
    }

    public void process(ProjectEventDto event) {
        askProjectionDomainService.process(event);
    }
}
