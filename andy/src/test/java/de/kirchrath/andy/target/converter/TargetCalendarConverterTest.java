package de.kirchrath.andy.target.converter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.appointment.api.AppointmentStatusDto;
import de.kirchrath.andy.target.Events;
import de.kirchrath.andy.task.api.TaskPriorityDto;
import de.kirchrath.andy.task.api.TaskStatusDto;

class TargetCalendarConverterTest {

    private static final String LINK = "https://andy.test/t/1/tasks/2";

    private final TargetCalendarConverter converter = new TargetCalendarConverter();
    private final TargetElementConverter elements = new TargetElementConverter();

    private String content(de.kirchrath.andy.task.api.TaskEventDto event) {
        return converter.toContent(elements.toElement(event, LINK));
    }

    @Test
    void thatATimedAppointmentShouldBecomeAnEventInUtcWithLocationAndLink() {
        // given
        var id = UUID.randomUUID();

        // when
        var content = converter.toContent(elements.toElement(Events.appointment(id, 3, "u", "Dentist", false, AppointmentStatusDto.SCHEDULED), LINK));

        // then
        assertThat(content).startsWith("BEGIN:VCALENDAR\r\n").endsWith("END:VEVENT\r\nEND:VCALENDAR\r\n")
                .contains("UID:" + id + "@andy\r\n", "SEQUENCE:3\r\n", "SUMMARY:Dentist\r\n", "DTSTART:20261224T093000Z\r\n",
                        "DTEND:20261224T103000Z\r\n", "LOCATION:Main street\r\n", "STATUS:CONFIRMED\r\n",
                        "DESCRIPTION:" + LINK + "\r\n", "URL:" + LINK + "\r\n");
    }

    @Test
    void thatAnAllDayAppointmentShouldEndTheDayAfterItsLastDayAndACancelledOneShouldBeCancelled() {
        // given
        var event = Events.appointment(UUID.randomUUID(), 1, "u", "Trip", true, AppointmentStatusDto.CANCELLED);

        // when
        var content = converter.toContent(elements.toElement(event, LINK));

        // then
        assertThat(content).contains("DTSTART;VALUE=DATE:20261224\r\n", "DTEND;VALUE=DATE:20261226\r\n",
                "STATUS:CANCELLED\r\n");
    }

    @Test
    void thatAnAppointmentWithoutAnEndOrLocationShouldLeaveThemOut() {
        // given
        var timed = Events.appointment(UUID.randomUUID(), 1, "u", "A", false, AppointmentStatusDto.SCHEDULED);
        var open = new de.kirchrath.andy.appointment.api.AppointmentEventDto(timed.id(), timed.audit(),
                new de.kirchrath.andy.appointment.api.AppointmentDataDto("A", Events.START, null, false, " ", "Bring it",
                        AppointmentStatusDto.SCHEDULED, null, timed.data().source(), null, null, "u", false, null,
                        java.util.List.of()));
        var allDay = new de.kirchrath.andy.appointment.api.AppointmentEventDto(timed.id(), timed.audit(),
                new de.kirchrath.andy.appointment.api.AppointmentDataDto("A", Events.START, null, true, null, null,
                        AppointmentStatusDto.SCHEDULED, null, timed.data().source(), null, null, "u", false, null,
                        java.util.List.of()));

        // when / then
        assertThat(converter.toContent(elements.toElement(open, LINK))).doesNotContain("DTEND", "LOCATION").contains("DESCRIPTION:Bring it\\n\\n");
        assertThat(converter.toContent(elements.toElement(allDay, LINK))).contains("DTEND;VALUE=DATE:20261225");
    }

    @Test
    void thatTheCriticalPriorityShouldBeTheHighestOfTheTargetAndGetACategory() {
        // when / then
        var critical = converter.toContent(elements.toElement(Events.task(UUID.randomUUID(), 1, "u", "Taxes", TaskPriorityDto.CRITICAL,
                TaskStatusDto.OPEN), LINK));
        assertThat(critical).contains("BEGIN:VTODO\r\n", "PRIORITY:1\r\n", "CATEGORIES:critical\r\n",
                "STATUS:NEEDS-ACTION\r\n", "DUE:20261224T093000Z\r\n", "DESCRIPTION:Pay\\; soon\\, please\\n\\n" + LINK + "\r\n")
                .doesNotContain("COMPLETED");
        assertThat(content(Events.task(UUID.randomUUID(), 1, "u", "T", TaskPriorityDto.HIGH, TaskStatusDto.OPEN)))
                .contains("PRIORITY:3\r\n").doesNotContain("CATEGORIES");
        assertThat(content(Events.task(UUID.randomUUID(), 1, "u", "T", TaskPriorityDto.NORMAL, TaskStatusDto.OPEN)))
                .contains("PRIORITY:5\r\n");
        assertThat(content(Events.task(UUID.randomUUID(), 1, "u", "T", TaskPriorityDto.LOW, TaskStatusDto.OPEN)))
                .contains("PRIORITY:9\r\n");
    }

    @Test
    void thatADoneTaskShouldBeCompletedAndATaskWithoutADueDateOrCompletionShouldLeaveThemOut() {
        // given
        var done = Events.task(UUID.randomUUID(), 1, "u", "T", TaskPriorityDto.NORMAL, TaskStatusDto.DONE);
        var bare = new de.kirchrath.andy.task.api.TaskEventDto(done.id(), done.audit(),
                new de.kirchrath.andy.task.api.TaskDataDto("T", " ", null, TaskPriorityDto.NORMAL, TaskStatusDto.DONE, null,
                        done.data().source(), null, null, "u", false, null, java.util.List.of()));

        // when / then
        assertThat(content(done)).contains("STATUS:COMPLETED\r\n", "COMPLETED:20261224T093000Z\r\n");
        assertThat(converter.toContent(elements.toElement(bare, LINK))).contains("STATUS:COMPLETED\r\n").doesNotContain("DUE", "COMPLETED:")
                .contains("DESCRIPTION:" + LINK);
    }

    @Test
    void thatLongAndMultiByteLinesShouldBeFoldedWithoutCuttingACharacter() {
        // given
        var title = "Ä".repeat(100) + "\\;\n,";

        // when
        var content = converter.toContent(elements.toElement(Events.task(UUID.randomUUID(), 1, "u", title, TaskPriorityDto.LOW,
                TaskStatusDto.OPEN), LINK));

        // then
        assertThat(content.split("\r\n")).allSatisfy(line ->
                assertThat(line.getBytes(java.nio.charset.StandardCharsets.UTF_8).length).isLessThanOrEqualTo(75));
        assertThat(content.replace("\r\n ", "")).contains("SUMMARY:" + "Ä".repeat(100) + "\\\\\\;\\n\\,");
    }

    @Test
    void thatAnElementShouldSurviveBeingKeptAsJsonAndAnUnreadableOneShouldBeAnError() {
        // given
        var element = elements.toElement(Events.appointment(UUID.randomUUID(), 4, "u", "Dentist", false,
                AppointmentStatusDto.SCHEDULED), LINK);

        // when / then
        var read = elements.fromJson(elements.toJson(element));
        assertThat(read).usingRecursiveComparison().withEqualsForType(java.time.OffsetDateTime::isEqual,
                java.time.OffsetDateTime.class).isEqualTo(element);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> elements.fromJson("{broken"))
                .isInstanceOf(IllegalStateException.class);
    }
}
