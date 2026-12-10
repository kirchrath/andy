package de.kirchrath.andy.ask.services;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.ask.dto.AskItemDto;
import de.kirchrath.andy.ask.dto.AskSearchDto;
import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.task.api.TaskEventDto;

@Service
public class AskApplicationService {

    private final AskProjectionDomainService projectionDomainService;
    private final AskItemDomainService itemDomainService;

    public AskApplicationService(AskProjectionDomainService projectionDomainService, AskItemDomainService itemDomainService) {
        this.projectionDomainService = projectionDomainService;
        this.itemDomainService = itemDomainService;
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

    public List<AskItemDto> search(AskSearchDto search) {
        return itemDomainService.find(search);
    }

    public AskItemDto item(UUID id) {
        return itemDomainService.get(id);
    }

    public List<AskItemDto> projects() {
        return itemDomainService.projects();
    }

    public void rebuildIfEmpty() {
        projectionDomainService.rebuildIfEmpty();
    }
}
