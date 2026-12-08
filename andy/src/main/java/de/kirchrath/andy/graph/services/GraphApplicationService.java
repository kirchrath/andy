package de.kirchrath.andy.graph.services;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.graph.dto.GraphDto;
import de.kirchrath.andy.graph.dto.NodeKindDto;
import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.task.api.TaskEventDto;

@Service
public class GraphApplicationService {

    private final GraphDomainService graphDomainService;
    private final GraphProjectionDomainService projectionDomainService;

    public GraphApplicationService(GraphDomainService graphDomainService, GraphProjectionDomainService projectionDomainService) {
        this.graphDomainService = graphDomainService;
        this.projectionDomainService = projectionDomainService;
    }

    public GraphDto graph(List<NodeKindDto> kinds, UUID project, String tag, LocalDate from, LocalDate to, boolean all, int limit) {
        return graphDomainService.graph(kinds, project, tag, from, to, all, limit);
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

    public void rebuild() {
        projectionDomainService.rebuild();
    }

    public void rebuildIfEmpty() {
        projectionDomainService.rebuildIfEmpty();
    }
}
