package de.kirchrath.andy.source.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.source.api.SourceTaskPriorityDto;
import de.kirchrath.andy.source.exception.SourceFetchException;

class CalendarParserTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    private static final LocalDate SINCE = LocalDate.of(2026, 1, 1);
    private static final ZonedDateTime UNTIL = ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, ZONE);

    private final CalendarParser parser = new CalendarParser();

    private static String calendar(String... components) {
        return "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//test//EN\r\n" + String.join("\r\n", components)
                + "\r\nEND:VCALENDAR\r\n";
    }

    private List<CalendarEntry> parse(String... components) {
        return parser.parse(calendar(components), SINCE, UNTIL, ZONE);
    }

    private static String event(String... lines) {
        return "BEGIN:VEVENT\r\nUID:e1\r\n" + String.join("\r\n", lines) + "\r\nEND:VEVENT";
    }

    private static String todo(String... lines) {
        return "BEGIN:VTODO\r\nUID:t1\r\n" + String.join("\r\n", lines) + "\r\nEND:VTODO";
    }

    @Test
    void thatAnEventWithAZoneShouldKeepItsData() {
        // when
        var entries = parse(event("DTSTART;TZID=Europe/Berlin:20260310T100000", "DTEND;TZID=Europe/Berlin:20260310T110000",
                "SUMMARY: Dentist ", "LOCATION:Main street 1", "DESCRIPTION:Bring the card"));

        // then
        assertThat(entries).singleElement().isInstanceOfSatisfying(CalendarEntry.Event.class, event -> {
            assertThat(event.title()).isEqualTo("Dentist");
            assertThat(event.start()).hasToString("2026-03-10T10:00+01:00");
            assertThat(event.end()).hasToString("2026-03-10T11:00+01:00");
            assertThat(event.allDay()).isFalse();
            assertThat(event.location()).isEqualTo("Main street 1");
            assertThat(event.description()).isEqualTo("Bring the card");
            assertThat(event.key()).startsWith("e1@2026-03-10T09:00");
        });
    }

    @Test
    void thatAnEventInUtcWithADurationShouldEndAfterIt() {
        // when
        var entries = parse(event("DTSTART:20260310T090000Z", "DURATION:PT1H30M", "SUMMARY:Call"));

        // then
        assertThat(entries).singleElement().isInstanceOfSatisfying(CalendarEntry.Event.class, event -> {
            assertThat(event.start()).hasToString("2026-03-10T10:00+01:00");
            assertThat(event.end()).hasToString("2026-03-10T11:30+01:00");
        });
    }

    @Test
    void thatAFloatingEventWithoutEndShouldUseTheZoneOfTheServer() {
        // when
        var entries = parse(event("DTSTART:20260310T100000", "SUMMARY:Lunch", "DESCRIPTION: ", "LOCATION:"));

        // then
        assertThat(entries).singleElement().isInstanceOfSatisfying(CalendarEntry.Event.class, event -> {
            assertThat(event.start()).hasToString("2026-03-10T10:00+01:00");
            assertThat(event.end()).isNull();
            assertThat(event.location()).isNull();
            assertThat(event.description()).isNull();
        });
    }

    @Test
    void thatAnAllDayEventShouldEndOnItsLastDay() {
        // when
        var entries = parse(
                event("DTSTART;VALUE=DATE:20260310", "DTEND;VALUE=DATE:20260311", "SUMMARY:Birthday"),
                "BEGIN:VEVENT\r\nUID:e2\r\nDTSTART;VALUE=DATE:20260310\r\nDTEND;VALUE=DATE:20260313\r\nSUMMARY:Trip\r\nEND:VEVENT",
                "BEGIN:VEVENT\r\nUID:e3\r\nDTSTART;VALUE=DATE:20260310\r\nSUMMARY:Open\r\nEND:VEVENT");

        // then
        assertThat(entries).hasSize(3).allSatisfy(entry -> assertThat(((CalendarEntry.Event) entry).allDay()).isTrue());
        assertThat(((CalendarEntry.Event) entries.get(0)).end()).isNull();
        assertThat(((CalendarEntry.Event) entries.get(1)).end()).hasToString("2026-03-12T00:00+01:00");
        assertThat(((CalendarEntry.Event) entries.get(2)).end()).isNull();
    }

    @Test
    void thatAnEventWithoutTitleShouldBeUntitled() {
        // when
        var entries = parse(event("DTSTART:20260310T100000Z"));

        // then
        assertThat(entries).singleElement().extracting(entry -> ((CalendarEntry.Event) entry).title())
                .isEqualTo("(untitled)");
    }

    @Test
    void thatEventsThatAreOverOrCancelledShouldBeLeftOut() {
        // when
        var entries = parse(
                event("DTSTART:20251210T100000Z", "DTEND:20251210T110000Z", "SUMMARY:Old"),
                "BEGIN:VEVENT\r\nUID:e2\r\nDTSTART;VALUE=DATE:20251231\r\nSUMMARY:Old day\r\nEND:VEVENT",
                "BEGIN:VEVENT\r\nUID:e3\r\nDTSTART;VALUE=DATE:20251231\r\nDTEND;VALUE=DATE:20260102\r\nSUMMARY:Running\r\nEND:VEVENT",
                "BEGIN:VEVENT\r\nUID:e4\r\nDTSTART:20260310T100000Z\r\nSTATUS:CANCELLED\r\nSUMMARY:Cancelled\r\nEND:VEVENT");

        // then
        assertThat(entries).singleElement().extracting(entry -> ((CalendarEntry.Event) entry).title())
                .isEqualTo("Running");
    }

    @Test
    void thatASeriesShouldBeExpandedWithItsExceptionsAndChanges() {
        // when
        var entries = parse(
                event("DTSTART;TZID=Europe/Berlin:20260302T100000", "DTEND;TZID=Europe/Berlin:20260302T110000",
                        "RRULE:FREQ=WEEKLY;COUNT=4", "EXDATE;TZID=Europe/Berlin:20260309T100000", "SUMMARY:Standup"),
                "BEGIN:VEVENT\r\nUID:e1\r\nRECURRENCE-ID;TZID=Europe/Berlin:20260316T100000\r\n"
                        + "DTSTART;TZID=Europe/Berlin:20260316T140000\r\nDTEND;TZID=Europe/Berlin:20260316T150000\r\n"
                        + "SUMMARY:Standup moved\r\nEND:VEVENT",
                "BEGIN:VEVENT\r\nUID:e1\r\nRECURRENCE-ID;TZID=Europe/Berlin:20260323T100000\r\n"
                        + "DTSTART;TZID=Europe/Berlin:20260323T100000\r\nSTATUS:CANCELLED\r\nSUMMARY:Standup\r\nEND:VEVENT");

        // then
        assertThat(entries).extracting(entry -> ((CalendarEntry.Event) entry).title(),
                entry -> ((CalendarEntry.Event) entry).start().toString())
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Standup", "2026-03-02T10:00+01:00"),
                        org.assertj.core.groups.Tuple.tuple("Standup moved", "2026-03-16T14:00+01:00"));
        assertThat(entries.stream().map(CalendarEntry::key).distinct()).hasSize(2);
    }

    @Test
    void thatASeriesShouldEndAtTheEndOfTheWindow() {
        // when
        var entries = parse(event("DTSTART;TZID=Europe/Berlin:20260302T100000", "RRULE:FREQ=MONTHLY", "SUMMARY:Rent"));

        // then
        assertThat(entries).hasSize(10);
    }

    @Test
    void thatAnAdditionalDateShouldBeAnInstance() {
        // when
        var entries = parse(event("DTSTART;TZID=Europe/Berlin:20260302T100000", "RDATE;TZID=Europe/Berlin:20260304T100000",
                "SUMMARY:Extra"));

        // then
        assertThat(entries).hasSize(2);
    }

    @Test
    void thatOtherComponentsAndChangedInstancesBeforeTheStartShouldBeLeftOut() {
        // when
        var entries = parse("BEGIN:VJOURNAL\r\nUID:j\r\nSUMMARY:Diary\r\nEND:VJOURNAL",
                "BEGIN:VEVENT\r\nUID:x\r\nRECURRENCE-ID:20251210T090000Z\r\nDTSTART:20251210T120000Z\r\n"
                        + "DTEND:20251210T130000Z\r\nSUMMARY:Past\r\nEND:VEVENT");

        // then
        assertThat(entries).isEmpty();
    }

    @Test
    void thatAChangedInstanceWithoutItsSeriesShouldBeKept() {
        // when
        var entries = parse("BEGIN:VEVENT\r\nUID:x\r\nRECURRENCE-ID:20260316T090000Z\r\nDTSTART:20260316T120000Z\r\n"
                + "SUMMARY:Alone\r\nEND:VEVENT");

        // then
        assertThat(entries).singleElement().extracting(entry -> ((CalendarEntry.Event) entry).title())
                .isEqualTo("Alone");
    }

    @Test
    void thatTasksShouldGetPriorityDueDateAndStatus() {
        // when
        var entries = parse(
                "BEGIN:VTODO\r\nUID:t1\r\nSUMMARY:High\r\nPRIORITY:1\r\nDUE;TZID=Europe/Berlin:20260320T170000\r\nEND:VTODO",
                "BEGIN:VTODO\r\nUID:t2\r\nSUMMARY:Low\r\nPRIORITY:7\r\nDUE;VALUE=DATE:20260321\r\nEND:VTODO",
                "BEGIN:VTODO\r\nUID:t3\r\nSUMMARY:Normal\r\nPRIORITY:5\r\nDESCRIPTION:Text\r\nEND:VTODO",
                "BEGIN:VTODO\r\nUID:t4\r\nPRIORITY:0\r\nSTATUS:COMPLETED\r\nEND:VTODO",
                "BEGIN:VTODO\r\nUID:t5\r\nSUMMARY:Done\r\nCOMPLETED:20260310T090000Z\r\nEND:VTODO");

        // then
        var todos = entries.stream().map(CalendarEntry.Todo.class::cast).toList();
        assertThat(todos).extracting(CalendarEntry.Todo::priority).containsExactly(SourceTaskPriorityDto.HIGH,
                SourceTaskPriorityDto.LOW, SourceTaskPriorityDto.NORMAL, SourceTaskPriorityDto.NORMAL,
                SourceTaskPriorityDto.NORMAL);
        assertThat(todos).extracting(CalendarEntry.Todo::completed).containsExactly(false, false, false, true, true);
        assertThat(todos.get(0).dueDate()).hasToString("2026-03-20T17:00+01:00");
        assertThat(todos.get(1).dueDate()).hasToString("2026-03-21T00:00+01:00");
        assertThat(todos.get(2).dueDate()).isNull();
        assertThat(todos.get(2).description()).isEqualTo("Text");
        assertThat(todos.get(3).title()).isEqualTo("(untitled)");
        assertThat(todos.get(0).key()).isEqualTo("t1");
    }

    @Test
    void thatCancelledTasksAndTasksCompletedBeforeTheStartShouldBeLeftOut() {
        // when
        var entries = parse(
                todo("SUMMARY:Cancelled", "STATUS:CANCELLED"),
                "BEGIN:VTODO\r\nUID:t2\r\nSUMMARY:Old\r\nCOMPLETED:20251210T090000Z\r\nEND:VTODO");

        // then
        assertThat(entries).isEmpty();
    }

    @Test
    void thatAnEntryThatCannotBeReadShouldResultIntoAFailure() {
        // when / then
        assertThatThrownBy(() -> parser.parse("not a calendar", SINCE, UNTIL, ZONE))
                .isInstanceOf(SourceFetchException.class);
    }
}
