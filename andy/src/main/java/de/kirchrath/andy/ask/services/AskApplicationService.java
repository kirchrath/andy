package de.kirchrath.andy.ask.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.task.api.TaskEventDto;

@Service
public class AskApplicationService {

    private final AskProjectionDomainService projectionDomainService;

    public AskApplicationService(AskProjectionDomainService projectionDomainService) {
        this.projectionDomainService = projectionDomainService;
    }

    public void process(TaskEventDto event) {
        projectionDomainService.applyTask(event);
    }

    public void process(NoteEventDto event) {
        projectionDomainService.applyNote(event);
    }

    public void process(AppointmentEventDto event) {
        projectionDomainService.applyAppointment(event);
    }

    public void process(ContractEventDto event) {
        projectionDomainService.applyContract(event);
    }

    public void process(InvoiceEventDto event) {
        projectionDomainService.applyInvoice(event);
    }

    public void process(ProjectEventDto event) {
        projectionDomainService.applyProject(event);
    }

    public void rebuildIfEmpty() {
        projectionDomainService.rebuildIfEmpty();
    }
}
