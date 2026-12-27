package de.kirchrath.andy.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentSource;
import de.kirchrath.andy.appointment.data.entity.AppointmentStatus;
import de.kirchrath.andy.appointment.data.repository.AppointmentRepository;
import de.kirchrath.andy.contract.data.entity.Contract;
import de.kirchrath.andy.contract.data.entity.ContractStatus;
import de.kirchrath.andy.contract.data.entity.NoticeUnit;
import de.kirchrath.andy.contract.data.repository.ContractRepository;
import de.kirchrath.andy.graph.config.GraphProperties;
import de.kirchrath.andy.graph.data.repository.GraphNodeRepository;
import de.kirchrath.andy.graph.inbound.GraphRebuildRunner;
import de.kirchrath.andy.graph.services.GraphApplicationService;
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

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class GraphRebuildIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private GraphNodeRepository nodeRepository;

    @Autowired
    private GraphApplicationService graphApplicationService;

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

    private long nodes() {
        return context.callInTenant(tenantId, nodeRepository::count);
    }

    private MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }

    private List<String> kinds() throws Exception {
        var body = mockMvc.perform(member(get("/t/{tenantId}/graph?all=true", tenantId))).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
        return objectMapper.readTree(body).get("nodes").valueStream().map(node -> node.get("kind").asString()).sorted().toList();
    }

    @Test
    void thatSeveralInstancesStartingAtOnceShouldResultIntoOneGraph() {
        // given
        fill();

        // when
        var starts = IntStream.range(0, 3).mapToObj(instance -> CompletableFuture.runAsync(
                () -> context.runInTenant(tenantId, graphApplicationService::rebuildIfEmpty))).toList();

        // then
        assertThat(starts).allSatisfy(start -> assertThat(start).succeedsWithin(Duration.ofSeconds(30)));
        assertThat(nodes()).isEqualTo(12);
    }

    @Test
    void thatRebuildingShouldReplaceTheGraphByTheCurrentDataOfAllModules() throws Exception {
        // given
        fill();
        assertThat(nodes()).isZero();

        // when
        mockMvc.perform(member(post("/t/{tenantId}/graph/rebuild", tenantId))).andExpect(status().isNoContent());
        mockMvc.perform(member(post("/t/{tenantId}/graph/rebuild", tenantId))).andExpect(status().isNoContent());

        // then
        assertThat(kinds()).containsExactly("APPOINTMENT", "CONTRACT", "DAY", "DAY", "DAY", "DAY", "DAY", "INVOICE", "NOTE", "PROJECT",
                "TAG", "TASK");
    }

    @Test
    void thatTheRunnerShouldBuildOnlyTheEmptyGraphsAndOnlyIfAskedFor() {
        // given
        fill();
        var disabled = new GraphRebuildRunner(new GraphProperties(java.time.ZoneId.of("Europe/Berlin"), false), activeTenantIds, context,
                graphApplicationService);
        var enabled = new GraphRebuildRunner(new GraphProperties(java.time.ZoneId.of("Europe/Berlin"), true), activeTenantIds, context,
                graphApplicationService);

        // when
        disabled.run(new DefaultApplicationArguments());

        // then
        assertThat(nodes()).isZero();

        // when
        enabled.run(new DefaultApplicationArguments());
        var built = nodes();
        context.runInTenant(tenantId, () -> noteRepository.save(Note.builder().source(NoteSource.MANUAL).title("Later").summary("s")
                .status(NoteStatus.ACTIVE).edited(false).build()));
        enabled.run(new DefaultApplicationArguments());

        // then
        assertThat(built).isEqualTo(12);
        assertThat(nodes()).isEqualTo(built);
    }

    @Test
    void thatAFailingTenantShouldNotStopTheRunner() {
        // given
        var failing = new GraphRebuildRunner(new GraphProperties(java.time.ZoneId.of("Europe/Berlin"), true), () -> List.of(UUID.randomUUID()),
                context, graphApplicationService);

        // when
        failing.run(new DefaultApplicationArguments());

        // then
        assertThat(nodes()).isZero();
    }
}
