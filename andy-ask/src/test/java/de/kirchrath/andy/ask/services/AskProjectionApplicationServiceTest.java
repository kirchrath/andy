package de.kirchrath.andy.ask.services;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.ask.dto.alert.AlertEventDto;
import de.kirchrath.andy.ask.dto.shopping.ShoppingItemEventDto;
import de.kirchrath.andy.ask.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.ask.dto.note.NoteEventDto;
import de.kirchrath.andy.ask.dto.project.ProjectEventDto;
import de.kirchrath.andy.ask.dto.task.TaskEventDto;

class AskProjectionApplicationServiceTest {

    private final AskProjectionDomainService domainService = mock(AskProjectionDomainService.class);
    private final AskProjectionApplicationService applicationService =
            new AskProjectionApplicationService(domainService);

    @Test
    void thatProcessingEventsShouldResultIntoDelegatingToTheDomainService() {
        // given
        var task = new TaskEventDto();
        var note = new NoteEventDto();
        var appointment = new AppointmentEventDto();
        var alert = new AlertEventDto();
        var shoppingItem = new ShoppingItemEventDto();
        var project = new ProjectEventDto();

        // when
        applicationService.process(task);
        applicationService.process(note);
        applicationService.process(appointment);
        applicationService.process(alert);
        applicationService.process(shoppingItem);
        applicationService.process(project);

        // then
        verify(domainService).process(task);
        verify(domainService).process(note);
        verify(domainService).process(appointment);
        verify(domainService).process(alert);
        verify(domainService).process(shoppingItem);
        verify(domainService).process(project);
    }
}
