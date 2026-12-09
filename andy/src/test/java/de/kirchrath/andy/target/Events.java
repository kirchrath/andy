package de.kirchrath.andy.target;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import de.kirchrath.andy.appointment.api.AppointmentDataDto;
import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.appointment.api.AppointmentSourceDto;
import de.kirchrath.andy.appointment.api.AppointmentStatusDto;
import de.kirchrath.andy.note.api.NoteDataDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.note.api.NoteSourceDto;
import de.kirchrath.andy.note.api.NoteStatusDto;
import de.kirchrath.andy.platform.api.AuditDto;
import de.kirchrath.andy.shopping.api.ShoppingItemDataDto;
import de.kirchrath.andy.shopping.api.ShoppingItemEventDto;
import de.kirchrath.andy.task.api.TaskDataDto;
import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.task.api.TaskPriorityDto;
import de.kirchrath.andy.task.api.TaskSourceDto;
import de.kirchrath.andy.task.api.TaskStatusDto;

/** Element events for the tests of the targets. */
public final class Events {

    public static final OffsetDateTime START = OffsetDateTime.parse("2026-12-24T10:30:00+01:00");

    private Events() {
    }

    public static AuditDto audit(long version) {
        return new AuditDto(START, START, "u", "u", version);
    }

    public static TaskEventDto task(UUID id, long version, String triggeredBy, String title, TaskPriorityDto priority,
            TaskStatusDto status) {
        return new TaskEventDto(id, audit(version), new TaskDataDto(title, "Pay; soon, please", START, priority, status,
                status == TaskStatusDto.DONE ? START : null, TaskSourceDto.MANUAL, null, null, triggeredBy, false, null,
                List.of()));
    }

    public static ShoppingItemEventDto shopping(UUID id, long version, String text, int quantity, boolean checked,
            boolean deleted) {
        return new ShoppingItemEventDto(id, audit(version),
                new ShoppingItemDataDto(text, quantity, checked, checked ? START : null, deleted));
    }

    public static NoteEventDto note(UUID id, long version, String triggeredBy, String title, boolean archived) {
        return new NoteEventDto(id, audit(version), new NoteDataDto(title, "Remember \"this\"", archived ? NoteStatusDto.ARCHIVED
                : NoteStatusDto.ACTIVE, archived ? START : null, NoteSourceDto.MANUAL, null, null, triggeredBy, false, null,
                List.of("home", "a\"b")));
    }

    public static AppointmentEventDto appointment(UUID id, long version, String triggeredBy, String title, boolean allDay,
            AppointmentStatusDto status) {
        return new AppointmentEventDto(id, audit(version), new AppointmentDataDto(title, START,
                allDay ? START.plusDays(1) : START.plusHours(1), allDay, "Main street", null, status, null,
                AppointmentSourceDto.MANUAL, null, null, triggeredBy, false, null, List.of()));
    }
}
