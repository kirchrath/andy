package de.kirchrath.andy.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.analysis.api.AnalysisTaskPriorityDto;
import de.kirchrath.andy.analysis.dto.ExtractedAppointmentDto;
import de.kirchrath.andy.analysis.dto.ExtractedNoteDto;
import de.kirchrath.andy.analysis.dto.ExtractedTaskDto;
import de.kirchrath.andy.note.data.repository.NoteRepository;
import de.kirchrath.andy.analysis.outbound.AiReachability;
import de.kirchrath.andy.analysis.outbound.ElementExtractor;
import de.kirchrath.andy.analysis.outbound.Reachability;
import de.kirchrath.andy.appointment.data.repository.AppointmentRepository;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.task.data.repository.TaskRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** The whole way of an input: planner, job on Kafka, worker, task event on Kafka, task. The AI is mocked. */
@SpringBootTest
@Import(TestcontainersConfig.class)
@TestPropertySource(properties = {"app.analysis.planner=true", "app.analysis.plan-interval=200ms"})
class AnalysisJobIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(60);

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TaskRepository taskRepository;

    @MockitoBean
    private ElementExtractor extractor;

    @MockitoBean
    private AiReachability reachability;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private NoteRepository noteRepository;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatAnInputShouldResultIntoItsTasksAppointmentsAndNotesAndAnAnalyzedInput() {
        // given
        when(reachability.check(any(), any())).thenReturn(Reachability.REACHABLE);
        when(extractor.extractAppointments(any(), any())).thenReturn(List.of(
                new ExtractedAppointmentDto("Dentist", java.time.OffsetDateTime.parse("2026-12-08T10:00:00Z"), null, false,
                        null, null, null)));
        when(extractor.extractNotes(any(), any())).thenReturn(List.of(new ExtractedNoteDto("Trip", "Ideas", null)));
        when(extractor.extractTasks(any(), any())).thenReturn(List.of(
                new ExtractedTaskDto("Buy milk", null, null, AnalysisTaskPriorityDto.NORMAL, null),
                new ExtractedTaskDto("Call Anna", "about the trip", null, AnalysisTaskPriorityDto.HIGH, null)));
        var id = UUID.randomUUID();
        context.callInTenant(tenantId, () -> {
            jdbcClient.sql("""
                    INSERT INTO ai_setting (id, type, model, created_date, last_modified_date, created_by,
                        last_modified_by, version)
                    VALUES (?, 'ANTHROPIC', 'claude', now(), now(), 'system', 'system', 0)""")
                    .param(UUID.randomUUID()).update();
            return jdbcClient.sql("""
                    INSERT INTO input (id, text, status, attempts, next_attempt_at, created_date, last_modified_date,
                        created_by, last_modified_by, version)
                    VALUES (?, 'Buy milk and call Anna', 'RECEIVED', 0, now(), now(), now(), 'system', 'system', 0)""")
                    .param(id).update();
        });

        // when / then
        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(context.callInTenant(tenantId, () -> jdbcClient.sql("SELECT status FROM input WHERE id = ?")
                    .param(id).query(String.class).single())).isEqualTo("ANALYZED");
            assertThat(context.callInTenant(tenantId, () -> taskRepository.findAll()))
                    .extracting(task -> task.title(), task -> task.sourceId())
                    .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple("Buy milk", id),
                            org.assertj.core.groups.Tuple.tuple("Call Anna", id));
            assertThat(context.callInTenant(tenantId, () -> appointmentRepository.findAll()))
                    .extracting(appointment -> appointment.title(), appointment -> appointment.sourceId())
                    .containsExactly(org.assertj.core.groups.Tuple.tuple("Dentist", id));
            assertThat(context.callInTenant(tenantId, () -> noteRepository.findAll()))
                    .extracting(note -> note.title(), note -> note.sourceId())
                    .containsExactly(org.assertj.core.groups.Tuple.tuple("Trip", id));
        });
    }
}
