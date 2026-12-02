package de.kirchrath.andy.graph.services;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.graph.dto.alert.AlertEventDto;
import de.kirchrath.andy.graph.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.graph.dto.contract.ContractEventDto;
import de.kirchrath.andy.graph.dto.invoice.InvoiceEventDto;
import de.kirchrath.andy.graph.dto.shopping.ShoppingItemEventDto;
import de.kirchrath.andy.graph.dto.note.NoteEventDto;
import de.kirchrath.andy.graph.dto.project.ProjectEventDto;
import de.kirchrath.andy.graph.dto.task.TaskEventDto;

class GraphProjectionApplicationServiceTest {

    private final GraphProjectionDomainService domainService = mock(GraphProjectionDomainService.class);
    private final GraphProjectionApplicationService applicationService =
            new GraphProjectionApplicationService(domainService);

    @Test
    void thatProcessingEventsShouldResultIntoDelegatingToTheDomainService() {
        // given
        var task = new TaskEventDto();
        var note = new NoteEventDto();
        var appointment = new AppointmentEventDto();
        var alert = new AlertEventDto();
        var invoice = new InvoiceEventDto();
        var contract = new ContractEventDto();
        var shoppingItem = new ShoppingItemEventDto();
        var project = new ProjectEventDto();

        // when
        applicationService.process(task);
        applicationService.process(note);
        applicationService.process(appointment);
        applicationService.process(alert);
        applicationService.process(invoice);
        applicationService.process(contract);
        applicationService.process(shoppingItem);
        applicationService.process(project);

        // then
        verify(domainService).process(task);
        verify(domainService).process(note);
        verify(domainService).process(appointment);
        verify(domainService).process(alert);
        verify(domainService).process(invoice);
        verify(domainService).process(contract);
        verify(domainService).process(shoppingItem);
        verify(domainService).process(project);
    }
}
