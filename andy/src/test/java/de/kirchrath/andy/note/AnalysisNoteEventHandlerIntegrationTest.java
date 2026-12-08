package de.kirchrath.andy.note;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.NoteSource;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import de.kirchrath.andy.note.data.repository.NoteRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
class AnalysisNoteEventHandlerIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private NoteRepository noteRepository;

    @Autowired
    private de.kirchrath.andy.note.services.NoteTags noteTags;

    @Autowired
    private org.springframework.transaction.support.TransactionTemplate transactionTemplate;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatANoteOfTheAnalysisDeliveredTwiceShouldResultIntoOneActiveNoteOfTheInput() {
        // given
        var id = UUID.randomUUID();
        var inputId = UUID.randomUUID();
        var otherId = UUID.randomUUID();
        var sourceId = UUID.randomUUID();
        var project = UUID.randomUUID();
        var json = """
                {"id": "%s", "inputId": "%s", "title": "Trip", "summary": "Ideas for the trip",
                 "tags": ["Travel", "#travel", "Ideas"], "projectId": "%s"}""".formatted(id, inputId, project);
        var other = """
                {"id": "%s", "inputId": "%s", "title": "Other", "summary": "Text", "origin": {"sourceId": "%s", "from": "a@andy.test", "subject": "Hi"}}""".formatted(otherId, inputId, sourceId);

        // when
        send(id, json);
        send(id, json);
        send(UUID.randomUUID(), other);

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(count()).isEqualTo(2));
        var note = context.callInTenant(tenantId, () -> noteRepository.findById(id)).orElseThrow();
        assertThat(note).extracting(Note::source, Note::sourceId, Note::title, Note::summary, Note::status, Note::edited)
                .containsExactly(NoteSource.MANUAL, inputId, "Trip", "Ideas for the trip", NoteStatus.ACTIVE, false);
        assertThat(context.callInTenant(tenantId, () -> tagsOf(note))).containsExactly("ideas", "travel");
        assertThat(note.projectId()).isEqualTo(project);
        var fromMail = context.callInTenant(tenantId, () -> noteRepository.findById(otherId)).orElseThrow();
        assertThat(fromMail.source()).isEqualTo(NoteSource.MAIL);
        assertThat(fromMail.originSourceId()).isEqualTo(sourceId);
        assertThat(fromMail.originFrom()).isEqualTo("a@andy.test");
        assertThat(fromMail.originSubject()).isEqualTo("Hi");
        assertThat(note.source()).isEqualTo(NoteSource.MANUAL);
        assertThat(note.originSourceId()).isNull();
        assertThat(count()).isEqualTo(2);
    }

    private java.util.List<String> tagsOf(Note note) {
        return transactionTemplate.execute(status -> noteTags.load(note).tags());
    }

    private long count() {
        return context.callInTenant(tenantId, () -> noteRepository.count());
    }

    private void send(UUID key, String json) {
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                        String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));
        var record = new ProducerRecord<>("andy_analysis_note", key, json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("andy-user", "user-sub".getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }
}
