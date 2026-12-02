package de.kirchrath.andy.graph.services;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.graph.dto.alert.AlertEventDto;
import de.kirchrath.andy.graph.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.graph.dto.contract.ContractEventDto;
import de.kirchrath.andy.graph.dto.invoice.InvoiceEventDto;
import de.kirchrath.andy.graph.dto.shopping.ShoppingItemEventDto;
import de.kirchrath.andy.graph.dto.note.NoteEventDto;
import de.kirchrath.andy.graph.dto.project.ProjectEventDto;
import de.kirchrath.andy.graph.dto.task.TaskEventDto;

@Service
public class GraphProjectionApplicationService {

    private final GraphProjectionDomainService graphProjectionDomainService;

    public GraphProjectionApplicationService(GraphProjectionDomainService graphProjectionDomainService) {
        this.graphProjectionDomainService = graphProjectionDomainService;
    }

    public void process(TaskEventDto event) {
        graphProjectionDomainService.process(event);
    }

    public void process(NoteEventDto event) {
        graphProjectionDomainService.process(event);
    }

    public void process(AppointmentEventDto event) {
        graphProjectionDomainService.process(event);
    }

    public void process(AlertEventDto event) {
        graphProjectionDomainService.process(event);
    }

    public void process(InvoiceEventDto event) {
        graphProjectionDomainService.process(event);
    }

    public void process(ContractEventDto event) {
        graphProjectionDomainService.process(event);
    }

    public void process(ShoppingItemEventDto event) {
        graphProjectionDomainService.process(event);
    }

    public void process(ProjectEventDto event) {
        graphProjectionDomainService.process(event);
    }
}
