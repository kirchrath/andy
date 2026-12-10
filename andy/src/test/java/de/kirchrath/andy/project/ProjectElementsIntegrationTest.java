package de.kirchrath.andy.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentSource;
import de.kirchrath.andy.appointment.data.entity.AppointmentStatus;
import de.kirchrath.andy.appointment.data.repository.AppointmentRepository;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteSource;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import de.kirchrath.andy.note.data.repository.NoteRepository;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.project.data.entity.Project;
import de.kirchrath.andy.project.data.entity.ProjectStatus;
import de.kirchrath.andy.project.data.repository.ProjectRepository;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskPriority;
import de.kirchrath.andy.task.data.entity.TaskSource;
import de.kirchrath.andy.task.data.entity.TaskStatus;
import de.kirchrath.andy.task.data.repository.TaskRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ProjectElementsIntegrationTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T10:00:00Z");

    private record Kind(String path, String body) {
    }

    private static final List<Kind> KINDS = List.of(
            new Kind("tasks", """
                    {"title": "T", "priority": "HIGH", %s "version": %d}"""),
            new Kind("appointments", """
                    {"title": "A", "start": "2030-01-01T00:00:00Z", "allDay": false, %s "version": %d}"""),
            new Kind("notes", """
                    {"title": "N", "summary": "S", %s "version": %d}"""));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private NoteRepository noteRepository;

    @Autowired
    private org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails kafkaConnectionDetails;

    @MockitoBean
    private EventPublisher eventPublisher;

    @MockitoBean
    private Push push;

    private UUID tenantId;
    private UUID userId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        userId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatAnActiveProjectShouldBeSettableAnUnavailableOneShouldResultIntoBadRequestAndAKeptOneStaysAllowed()
            throws Exception {
        // given
        var active = project("Moving", ProjectStatus.ACTIVE);
        var proposed = project("Idea", ProjectStatus.PROPOSED);
        for (var kind : KINDS) {
            var id = switch (kind.path()) {
                case "tasks" -> task(null, false).id();
                case "appointments" -> appointment(null, false).id();
                default -> note(null, false).id();
            };
            var path = "/t/{tenantId}/" + kind.path() + "/{id}";

            // when / then
            update(path, id, kind.body().formatted("\"projectId\": \"" + proposed.id() + "\",", 0), 400);
            update(path, id, kind.body().formatted("\"projectId\": \"" + UUID.randomUUID() + "\",", 0), 400);
            update(path, id, kind.body().formatted("\"projectId\": \"" + active.id() + "\",", 0), 200)
                    .andExpect(jsonPath("$.data.projectId").value(active.id().toString()));
            archive(active);
            update(path, id, kind.body().formatted("\"projectId\": \"" + active.id() + "\",", 1), 200)
                    .andExpect(jsonPath("$.data.projectId").value(active.id().toString()));
            update(path, id, kind.body().formatted("", 2), 200)
                    .andExpect(jsonPath("$.data.projectId").doesNotExist());
            reactivate(active);
        }
    }

    @Test
    void thatListingByProjectShouldResultIntoOnlyItsElementsAlsoWithOtherFilters() throws Exception {
        // given
        var moving = project("Moving", ProjectStatus.ACTIVE);
        task(moving.id(), false);
        task(moving.id(), false);
        task(null, false);
        appointment(moving.id(), false);
        appointment(null, false);
        note(moving.id(), false);
        note(null, false);

        // when / then
        list("tasks", moving).andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].projectId").value(moving.id().toString()));
        list("tasks", moving, "status", "DONE").andExpect(jsonPath("$.totalCount").value(0));
        list("appointments", moving).andExpect(jsonPath("$.totalCount").value(1));
        list("appointments", moving, "period", "PAST").andExpect(jsonPath("$.totalCount").value(0));
        list("notes", moving).andExpect(jsonPath("$.totalCount").value(1));
        list("notes", moving, "status", "ARCHIVED").andExpect(jsonPath("$.totalCount").value(0));
        list("tasks", project("Other", ProjectStatus.ACTIVE)).andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void thatARejectedProjectShouldBeRemovedFromTheUneditedElementsOnly() {
        // given
        var rejected = project("Idea", ProjectStatus.REJECTED);
        var task = task(rejected.id(), false);
        var editedTask = task(rejected.id(), true);
        var appointment = appointment(rejected.id(), false);
        var editedAppointment = appointment(rejected.id(), true);
        var note = note(rejected.id(), false);
        var editedNote = note(rejected.id(), true);
        clearInvocations(eventPublisher, push);

        // when
        send(rejected, "ACTIVE");
        send(rejected, "REJECTED");

        // then
        org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(30)).untilAsserted(() -> {
            assertThat(inTenant(() -> taskRepository.findById(task.id()).orElseThrow()).projectId()).isNull();
            assertThat(inTenant(() -> appointmentRepository.findById(appointment.id()).orElseThrow()).projectId())
                    .isNull();
            assertThat(inTenant(() -> noteRepository.findById(note.id()).orElseThrow()).projectId()).isNull();
        });
        assertThat(inTenant(() -> taskRepository.findById(editedTask.id()).orElseThrow()).projectId())
                .isEqualTo(rejected.id());
        assertThat(inTenant(() -> appointmentRepository.findById(editedAppointment.id()).orElseThrow()).projectId())
                .isEqualTo(rejected.id());
        assertThat(inTenant(() -> noteRepository.findById(editedNote.id()).orElseThrow()).projectId())
                .isEqualTo(rejected.id());
        verify(eventPublisher, org.mockito.Mockito.timeout(10_000).times(3)).publish(any(), any(), any());
    }

    private <T> T inTenant(java.util.function.Supplier<T> supplier) {
        return context.callInTenant(tenantId, supplier::get);
    }

    private void send(Project project, String status) {
        var json = """
                {"id": "%1$s", "audit": {"createdDate": "%2$s", "lastModifiedDate": "%2$s", "createdBy": "u",
                 "lastModifiedBy": "u", "version": 0}, "data": {"name": "%3$s", "status": "%4$s"}}"""
                .formatted(project.id(), NOW, project.name(), status);
        var producer = new org.springframework.kafka.core.KafkaTemplate<>(
                new org.springframework.kafka.core.DefaultKafkaProducerFactory<>(
                        Map.<String, Object>of(org.apache.kafka.clients.producer.ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                                String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                        new org.apache.kafka.common.serialization.UUIDSerializer(),
                        new org.apache.kafka.common.serialization.StringSerializer()));
        var record = new org.apache.kafka.clients.producer.ProducerRecord<>("andy_project_project", project.id(), json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        record.headers().add("andy-user", "user-sub".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }

    private org.springframework.test.web.servlet.ResultActions update(String path, UUID id, String body, int expected)
            throws Exception {
        return mockMvc.perform(member(put(path, tenantId, id)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(expected));
    }

    private org.springframework.test.web.servlet.ResultActions list(String path, Project project, String... params)
            throws Exception {
        var request = member(get("/t/{tenantId}/" + path, tenantId)).param("project", project.id().toString());
        for (var index = 0; index < params.length; index += 2) {
            request.param(params[index], params[index + 1]);
        }
        return mockMvc.perform(request).andExpect(status().isOk());
    }

    private void archive(Project project) {
        context.runInTenant(tenantId, () -> projectRepository.save(
                projectRepository.findById(project.id()).orElseThrow().toBuilder().status(ProjectStatus.ARCHIVED).build()));
    }

    private void reactivate(Project project) {
        context.runInTenant(tenantId, () -> projectRepository.save(
                projectRepository.findById(project.id()).orElseThrow().toBuilder().status(ProjectStatus.ACTIVE).build()));
    }

    private Project project(String name, ProjectStatus status) {
        return context.callInTenant(tenantId, () -> projectRepository.save(
                Project.builder().name(name).nameKey(name.toLowerCase()).status(status).build()));
    }

    private Task task(UUID projectId, boolean edited) {
        return context.callInTenant(tenantId, () -> taskRepository.save(Task.builder().source(TaskSource.MANUAL)
                .title("Task").priority(TaskPriority.NORMAL).status(TaskStatus.OPEN).edited(edited)
                .projectId(projectId).build()));
    }

    private Appointment appointment(UUID projectId, boolean edited) {
        var start = OffsetDateTime.now().plusDays(1);
        return context.callInTenant(tenantId, () -> appointmentRepository.save(Appointment.builder()
                .source(AppointmentSource.MANUAL).title("Appointment").start(start).allDay(false).effectiveEnd(start)
                .status(AppointmentStatus.SCHEDULED).edited(edited).projectId(projectId).build()));
    }

    private Note note(UUID projectId, boolean edited) {
        return context.callInTenant(tenantId, () -> noteRepository.save(Note.builder().source(NoteSource.MANUAL)
                .title("Note").summary("Summary").status(NoteStatus.ACTIVE).edited(edited).projectId(projectId)
                .build()));
    }

    private MockHttpServletRequestBuilder member(MockHttpServletRequestBuilder request) {
        return request.with(jwt().jwt(token -> token.subject(userId.toString())
                .claim("andy_tenants", List.of(Map.of("id", tenantId.toString(), "role", "MEMBER")))));
    }
}
