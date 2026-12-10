package de.kirchrath.andy.target.inbound;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.appointment.api.AppointmentStatusDto;
import de.kirchrath.andy.target.Events;
import de.kirchrath.andy.target.services.TargetSyncApplicationService;
import de.kirchrath.andy.task.api.TaskPriorityDto;
import de.kirchrath.andy.task.api.TaskStatusDto;

class TargetEventHandlersTest {

    private final TargetSyncApplicationService service = mock(TargetSyncApplicationService.class);

    @Test
    void thatTheEventsOfTheElementsShouldBeCollected() {
        // given
        var task = Events.task(UUID.randomUUID(), 1, "u", "T", TaskPriorityDto.LOW, TaskStatusDto.OPEN);
        var appointment = Events.appointment(UUID.randomUUID(), 1, "u", "A", false, AppointmentStatusDto.SCHEDULED);

        var note = Events.note(UUID.randomUUID(), 1, "u", "N", false);

        var item = Events.shopping(UUID.randomUUID(), 1, "Milk", 1, false, false);

        // when
        new TargetShoppingEventHandler(service).handle(item);
        new TargetTaskEventHandler(service).handle(task);
        new TargetAppointmentEventHandler(service).handle(appointment);
        new TargetNoteEventHandler(service).handle(note);

        // then
        verify(service).collect(task);
        verify(service).collect(appointment);
        verify(service).collect(note);
        verify(service).collect(item);
    }
}
