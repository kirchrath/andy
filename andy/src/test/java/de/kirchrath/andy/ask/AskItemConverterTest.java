package de.kirchrath.andy.ask;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.appointment.api.AppointmentDataDto;
import de.kirchrath.andy.appointment.api.AppointmentEventDto;
import de.kirchrath.andy.appointment.api.AppointmentSourceDto;
import de.kirchrath.andy.appointment.api.AppointmentStatusDto;
import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.converter.AskItemConverter;
import de.kirchrath.andy.ask.data.entity.AskKind;
import de.kirchrath.andy.contract.api.ContractDataDto;
import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.contract.api.ContractIntervalDto;
import de.kirchrath.andy.contract.api.ContractStatusDto;
import de.kirchrath.andy.invoice.api.InvoiceDataDto;
import de.kirchrath.andy.invoice.api.InvoiceEventDto;
import de.kirchrath.andy.invoice.api.InvoiceStatusDto;
import de.kirchrath.andy.note.api.NoteDataDto;
import de.kirchrath.andy.note.api.NoteEventDto;
import de.kirchrath.andy.note.api.NoteSourceDto;
import de.kirchrath.andy.note.api.NoteStatusDto;
import de.kirchrath.andy.platform.api.AuditDto;
import de.kirchrath.andy.project.api.ProjectDataDto;
import de.kirchrath.andy.project.api.ProjectEventDto;
import de.kirchrath.andy.project.api.ProjectStatusDto;
import de.kirchrath.andy.task.api.TaskDataDto;
import de.kirchrath.andy.task.api.TaskEventDto;
import de.kirchrath.andy.task.api.TaskPriorityDto;
import de.kirchrath.andy.task.api.TaskSourceDto;
import de.kirchrath.andy.task.api.TaskStatusDto;

class AskItemConverterTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-03-01T10:00:00Z");
    private static final AuditDto AUDIT = new AuditDto(NOW, NOW.plusHours(1), "u", "u", 3L);
    private static final UUID ID = UUID.randomUUID();
    private static final UUID PROJECT = UUID.randomUUID();

    private final AskItemConverter converter = new AskItemConverter(new AskProperties(ZoneId.of("Europe/Berlin"), true, null, java.time.Duration.ofSeconds(5), 10));

    @Test
    void thatATaskShouldBecomeAnItemWithItsDescriptionAndTags() {
        // given
        var open = new TaskEventDto(ID, AUDIT, new TaskDataDto("Pack", "boxes", NOW, TaskPriorityDto.HIGH, TaskStatusDto.OPEN, null,
                TaskSourceDto.MANUAL, null, null, null, false, PROJECT, List.of("home")));
        var done = new TaskEventDto(ID, AUDIT, new TaskDataDto("Pack", null, null, TaskPriorityDto.HIGH, TaskStatusDto.DONE, NOW,
                TaskSourceDto.MANUAL, null, null, null, false, null, null));

        // when
        var item = converter.fromTask(open);
        var finished = converter.fromTask(done);

        // then
        assertThat(item.kind()).isEqualTo(AskKind.TASK);
        assertThat(item.body()).isEqualTo("boxes");
        assertThat(item).extracting("active", "startsAt", "projectId", "tags", "version")
                .containsExactly(true, NOW, PROJECT, List.of("home"), 3L);
        assertThat(finished).extracting("active", "body", "tags").containsExactly(false, "", List.of());
    }

    @Test
    void thatANoteShouldBelongToItsCreationAndAnAppointmentToItsBeginning() {
        // given
        var note = new NoteEventDto(ID, AUDIT, new NoteDataDto("Idea", "text", NoteStatusDto.ARCHIVED, null, NoteSourceDto.MANUAL,
                null, null, null, false, null, List.of("a")));
        var appointment = new AppointmentEventDto(ID, AUDIT, new AppointmentDataDto("Dentist", NOW, NOW.plusHours(1), false, "Berlin",
                "teeth", AppointmentStatusDto.SCHEDULED, null, AppointmentSourceDto.MANUAL, null, null, null, false, null, null));

        // when
        var noteItem = converter.fromNote(note);
        var appointmentItem = converter.fromAppointment(appointment);

        var cancelled = converter.fromAppointment(new AppointmentEventDto(ID, AUDIT, new AppointmentDataDto("X", NOW, null, true, null,
                null, AppointmentStatusDto.CANCELLED, null, AppointmentSourceDto.MANUAL, null, null, null, false, null, null)));

        // then
        assertThat(cancelled).extracting("active", "body").containsExactly(false, "");
        assertThat(noteItem).extracting("kind", "active", "startsAt", "body").containsExactly(AskKind.NOTE, false, NOW, "text");
        assertThat(appointmentItem).extracting("kind", "active", "startsAt", "endsAt", "body")
                .containsExactly(AskKind.APPOINTMENT, true, NOW, NOW.plusHours(1), "Berlin\nteeth");
    }

    @Test
    void thatAContractAndAnInvoiceShouldCarryTheirDetailsAndAGoneOneNone() {
        // given
        var contract = new ContractEventDto(ID, AUDIT, new ContractDataDto("Telekom", "Internet", "C-1", null, null, null, null,
                new BigDecimal("29.90"), "EUR", ContractIntervalDto.MONTHLY, LocalDate.of(2026, 5, 1), false, 4,
                ContractStatusDto.ACTIVE, LocalDate.of(2027, 1, 1), false, false));
        var bare = new ContractEventDto(ID, AUDIT, new ContractDataDto(null, "Bare", null, null, null, null, null, null, null, null,
                null, false, 4, ContractStatusDto.ENDED, null, false, false));
        var goneContract = new ContractEventDto(ID, AUDIT, new ContractDataDto(null, "Gone", null, null, null, null, null, null, null,
                null, null, false, 4, ContractStatusDto.ACTIVE, null, false, true));
        var invoice = new InvoiceEventDto(ID, AUDIT, new InvoiceDataDto("Telekom", "R-1", new BigDecimal("30"), "EUR",
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 1), null, InvoiceStatusDto.PAID, LocalDate.of(2026, 2, 20), false, false));
        var undated = new InvoiceEventDto(ID, AUDIT, new InvoiceDataDto("Shop", null, null, null, LocalDate.of(2026, 2, 1), null, null,
                InvoiceStatusDto.OPEN, null, false, false));
        var nothing = new InvoiceEventDto(ID, AUDIT, new InvoiceDataDto("Shop", null, null, null, null, null, null,
                InvoiceStatusDto.OPEN, null, false, false));
        var goneInvoice = new InvoiceEventDto(ID, AUDIT, new InvoiceDataDto("Shop", null, null, null, null, null, null,
                InvoiceStatusDto.OPEN, null, false, true));

        var amountOnly = new ContractEventDto(ID, AUDIT, new ContractDataDto(" ", "Flat", null, null, null, null, null,
                new BigDecimal("5"), "EUR", null, null, false, 4, ContractStatusDto.ACTIVE, null, false, false));

        // then
        assertThat(converter.fromContract(amountOnly).body()).isEqualTo("5 EUR");
        var contractItem = converter.fromContract(contract);
        assertThat(contractItem.body()).isEqualTo("Telekom\nC-1\n29.90 EUR MONTHLY\nends 2027-01-01");
        assertThat(contractItem.startsAt()).isEqualTo(LocalDate.of(2026, 5, 1).atStartOfDay(ZoneId.of("Europe/Berlin")).toOffsetDateTime());
        assertThat(converter.fromContract(bare)).extracting("body", "active", "startsAt").containsExactly("", false, null);
        assertThat(converter.fromContract(goneContract)).isNull();
        var invoiceItem = converter.fromInvoice(invoice);
        assertThat(invoiceItem.body()).isEqualTo("R-1\n30 EUR\ninvoice date 2026-02-01\npaid 2026-02-20");
        assertThat(invoiceItem).extracting("title", "active").containsExactly("Telekom", false);
        assertThat(converter.fromInvoice(undated)).extracting("startsAt", "active")
                .containsExactly(LocalDate.of(2026, 2, 1).atStartOfDay(ZoneId.of("Europe/Berlin")).toOffsetDateTime(), true);
        assertThat(converter.fromInvoice(nothing).startsAt()).isNull();
        assertThat(converter.fromInvoice(goneInvoice)).isNull();
    }

    @Test
    void thatARejectedProjectShouldHaveNoItem() {
        // given
        var active = new ProjectEventDto(ID, AUDIT, new ProjectDataDto("Move", null, ProjectStatusDto.ACTIVE));
        var rejected = new ProjectEventDto(ID, AUDIT, new ProjectDataDto("No", "x", ProjectStatusDto.REJECTED));

        // then
        assertThat(converter.fromProject(active)).extracting("kind", "active", "body").containsExactly(AskKind.PROJECT, true, "");
        assertThat(converter.fromProject(rejected)).isNull();
        assertThat(converter.fromProject(new ProjectEventDto(ID, AUDIT, new ProjectDataDto("Old", null, ProjectStatusDto.ARCHIVED))).active())
                .isFalse();
    }
}
