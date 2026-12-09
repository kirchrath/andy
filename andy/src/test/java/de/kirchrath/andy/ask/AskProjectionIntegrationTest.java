package de.kirchrath.andy.ask;

import static org.assertj.core.api.Assertions.assertThat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.support.TransactionTemplate;
import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentSource;
import de.kirchrath.andy.appointment.data.entity.AppointmentStatus;
import de.kirchrath.andy.appointment.data.repository.AppointmentRepository;
import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.ContractStatus;
import de.kirchrath.andy.contract.data.entity.NoticeUnit;
import de.kirchrath.andy.contract.data.repository.ContractRepository;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.InvoiceStatus;
import de.kirchrath.andy.invoice.data.repository.InvoiceRepository;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteSource;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import de.kirchrath.andy.note.data.repository.NoteRepository;
import de.kirchrath.andy.note.services.NoteTags;
import de.kirchrath.andy.platform.api.ActiveTenantIds;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.project.data.entity.Project;
import de.kirchrath.andy.project.data.entity.ProjectStatus;
import de.kirchrath.andy.project.data.repository.ProjectRepository;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskPriority;
import de.kirchrath.andy.task.data.entity.TaskSource;
import de.kirchrath.andy.task.data.entity.TaskStatus;
import de.kirchrath.andy.task.data.repository.TaskRepository;
import de.kirchrath.andy.task.services.TaskTags;
import de.kirchrath.andy.tenant.services.TenantApplicationService;
import de.kirchrath.andy.ask.config.AskProperties;
import de.kirchrath.andy.ask.data.entity.AskItem;
import de.kirchrath.andy.ask.data.entity.AskKind;
import de.kirchrath.andy.ask.data.repository.AskItemRepository;
import de.kirchrath.andy.ask.inbound.AskRebuildRunner;
import de.kirchrath.andy.ask.services.AskApplicationService;
import de.kirchrath.andy.contract.api.ContractEventSource;
import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.contract.api.ContractDataDto;
import de.kirchrath.andy.project.api.ProjectEventSource;
import de.kirchrath.andy.task.api.TaskEventSource;
import de.kirchrath.andy.platform.api.AuditDto;

@SpringBootTest
@Import(TestcontainersConfig.class)
class AskProjectionIntegrationTest {

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private AskItemRepository itemRepository;

    @Autowired
    private AskApplicationService applicationService;

    @Autowired
    private ActiveTenantIds activeTenantIds;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskTags taskTags;

    @Autowired
    private NoteRepository noteRepository;

    @Autowired
    private NoteTags noteTags;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private ContractRepository contractRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private TaskEventSource tasks;

    @Autowired
    private ContractEventSource contracts;

    @Autowired
    private ProjectEventSource projects;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    private void fill() {
        context.runInTenant(tenantId, () -> {
            var project = projectRepository.save(Project.builder().name("Move").nameKey("move").status(ProjectStatus.ACTIVE).build());
            projectRepository.save(Project.builder().name("No").nameKey("no").status(ProjectStatus.REJECTED).build());
            var task = taskRepository.save(Task.builder().source(TaskSource.MANUAL).title("Pack").priority(TaskPriority.NORMAL)
                    .status(TaskStatus.OPEN).edited(false).projectId(project.id()).dueDate(OffsetDateTime.parse("2026-04-02T10:00:00Z")).build());
            transactionTemplate.executeWithoutResult(s -> taskTags.replace(task, List.of("home")));
            var note = noteRepository.save(Note.builder().source(NoteSource.MANUAL).title("Idea").summary("s").status(NoteStatus.ACTIVE)
                    .edited(false).build());
            transactionTemplate.executeWithoutResult(s -> noteTags.replace(note, List.of("home")));
            appointmentRepository.save(Appointment.builder().source(AppointmentSource.MANUAL).title("Dentist")
                    .start(OffsetDateTime.parse("2099-01-01T09:00:00Z")).allDay(false).effectiveEnd(OffsetDateTime.parse("2099-01-01T09:00:00Z"))
                    .status(AppointmentStatus.SCHEDULED).edited(false).build());
            var contract = contractRepository.save(Contract.builder().title("Internet").status(ContractStatus.ACTIVE).leadWeeks(4)
                    .startDate(LocalDate.of(2099, 1, 1)).durationMonths(12).noticeAmount(1).noticeUnit(NoticeUnit.MONTHS).build());
            invoiceRepository.save(Invoice.builder().sender("Telekom").status(InvoiceStatus.OPEN).contractId(contract.id())
                    .amount(BigDecimal.ONE).dueDate(LocalDate.of(2099, 3, 1)).build());
        });
    }

    private List<AskItem> items() {
        return context.callInTenant(tenantId, () -> (List<AskItem>) (Object) java.util.stream.StreamSupport
                .stream(itemRepository.findAll().spliterator(), false).toList());
    }

    @Test
    void thatTheRunnerShouldBuildOnlyTheEmptyItemsAndOnlyIfAskedFor() {
        // given
        fill();
        var disabled = new AskRebuildRunner(new AskProperties(java.time.ZoneId.of("Europe/Berlin"), false, null, java.time.Duration.ofSeconds(5), 10), activeTenantIds, context,
                applicationService);
        var enabled = new AskRebuildRunner(new AskProperties(java.time.ZoneId.of("Europe/Berlin"), true, null, java.time.Duration.ofSeconds(5), 10), activeTenantIds, context,
                applicationService);

        // when
        disabled.run(new DefaultApplicationArguments());

        // then
        assertThat(items()).isEmpty();

        // when
        enabled.run(new DefaultApplicationArguments());
        var built = items();
        context.runInTenant(tenantId, () -> noteRepository.save(Note.builder().source(NoteSource.MANUAL).title("Later").summary("s")
                .status(NoteStatus.ACTIVE).edited(false).build()));
        enabled.run(new DefaultApplicationArguments());

        // then
        assertThat(built).extracting(AskItem::kind).containsExactlyInAnyOrder(AskKind.PROJECT, AskKind.TASK, AskKind.NOTE,
                AskKind.APPOINTMENT, AskKind.CONTRACT, AskKind.INVOICE);
        assertThat(items()).hasSameSizeAs(built);
    }

    @Test
    void thatAFailingTenantShouldNotStopTheRunner() {
        // given
        var failing = new AskRebuildRunner(new AskProperties(java.time.ZoneId.of("Europe/Berlin"), true, null, java.time.Duration.ofSeconds(5), 10),
                () -> List.of(UUID.randomUUID()), context, applicationService);

        // when
        failing.run(new DefaultApplicationArguments());

        // then
        assertThat(items()).isEmpty();
    }

    @Test
    void thatEventsShouldSetChangeAndRemoveItemsAndOldVersionsShouldBeIgnored() {
        // given
        fill();
        context.runInTenant(tenantId, applicationService::rebuildIfEmpty);
        var task = context.callInTenant(tenantId, () -> tasks.events()).getFirst();
        var newer = new de.kirchrath.andy.task.api.TaskEventDto(task.id(), new AuditDto(task.audit().createdDate(),
                task.audit().lastModifiedDate(), "u", "u", task.audit().version() + 1),
                new de.kirchrath.andy.task.api.TaskDataDto("Renamed", null, null, task.data().priority(), task.data().status(), null,
                        task.data().source(), null, null, null, false, null, List.of()));
        var contract = context.callInTenant(tenantId, () -> contracts.events()).getFirst();
        var gone = new ContractEventDto(contract.id(), new AuditDto(contract.audit().createdDate(), contract.audit().lastModifiedDate(),
                "u", "u", contract.audit().version() + 1), new ContractDataDto(null, "Gone", null, null, null, null, null, null, null,
                null, null, false, 4, contract.data().status(), null, false, true));

        // when
        context.runInTenant(tenantId, () -> applicationService.process(task));
        context.runInTenant(tenantId, () -> applicationService.process(newer));
        context.runInTenant(tenantId, () -> applicationService.process(task));
        context.runInTenant(tenantId, () -> applicationService.process(gone));
        context.runInTenant(tenantId, () -> applicationService.process(gone));

        // then
        assertThat(items()).extracting(AskItem::title).contains("Renamed").doesNotContain("Pack", "Internet");
        assertThat(items()).filteredOn(item -> item.kind() == AskKind.TASK).hasSize(1);
    }

    @Test
    void thatEveryKindOfEventShouldResultIntoItsItem() {
        // given
        fill();

        // when
        context.runInTenant(tenantId, () -> {
            projects.events().forEach(applicationService::process);
            tasks.events().forEach(applicationService::process);
            contracts.events().forEach(applicationService::process);
        });

        // then
        assertThat(items()).extracting(AskItem::kind).contains(AskKind.PROJECT, AskKind.TASK, AskKind.CONTRACT);
    }
}
