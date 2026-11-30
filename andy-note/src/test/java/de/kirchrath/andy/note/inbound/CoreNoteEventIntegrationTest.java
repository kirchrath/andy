package de.kirchrath.andy.note.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import de.kirchrath.andy.note.config.TestcontainersConfig;
import de.kirchrath.andy.note.data.entity.Note;
import de.kirchrath.andy.note.data.entity.LifeArea;
import de.kirchrath.andy.note.data.entity.NoteSource;
import de.kirchrath.andy.note.data.entity.OriginSource;
import de.kirchrath.andy.note.data.entity.NoteStatus;
import de.kirchrath.andy.note.data.repository.CoreNoteProjectionRepository;
import de.kirchrath.andy.note.data.entity.ProjectProjection;
import de.kirchrath.andy.note.data.entity.ProjectStatus;
import de.kirchrath.andy.note.data.repository.NoteRepository;
import de.kirchrath.andy.note.data.repository.NoteTagRepository;
import de.kirchrath.andy.note.data.repository.ProjectProjectionRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class CoreNoteEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String CORE_NOTE_TOPIC = "andy_core_note";
    private static final String NOTE_TOPIC = "andy_note_note";
    private static final String DLT = "andy_note_dlt";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private NoteRepository noteRepository;

    @Autowired
    private NoteTagRepository noteTagRepository;

    @Autowired
    private CoreNoteProjectionRepository projectionRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private KafkaTemplate<UUID, String> coreProducer;
    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        noteTagRepository.deleteAll();
        noteRepository.deleteAll();
        projectionRepository.deleteAll();
        projectProjectionRepository.deleteAll();
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        coreProducer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                KafkaTestUtils.producerProps(bootstrapServers), new UUIDSerializer(), new StringSerializer()));
        var consumerProps = KafkaTestUtils.consumerProps(bootstrapServers, "test-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        consumer = new DefaultKafkaConsumerFactory<>(consumerProps, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        consumer.subscribe(List.of(NOTE_TOPIC, DLT));
        await().atMost(TIMEOUT).until(() -> {
            consumer.poll(Duration.ofMillis(100));
            return !consumer.assignment().isEmpty();
        });
    }

    @AfterEach
    void tearDown() {
        consumer.close();
        coreProducer.destroy();
    }

    @Test
    void thatANewCoreNoteShouldResultIntoAnActiveNoteAndAPublishedNoteEvent() {
        // given
        var coreNoteId = UUID.randomUUID();

        // when
        sendCoreNote(coreNoteId, 0, "Owners meeting", "Roof will be renovated in May");

        // then
        var event = awaitRecord(NOTE_TOPIC);
        var note = noteRepository.findBySourceAndSourceId(NoteSource.CORE, coreNoteId).orElseThrow();
        assertThat(note.title()).isEqualTo("Owners meeting");
        assertThat(note.summary()).isEqualTo("Roof will be renovated in May");
        assertThat(note.status()).isEqualTo(NoteStatus.ACTIVE);
        assertThat(note.edited()).isFalse();
        assertThat(note.area()).isEqualTo(LifeArea.WORK);
        assertThat(projectionRepository.findByCoreNoteId(coreNoteId).orElseThrow().version()).isZero();
        assertThat(event.get("id").asString()).isEqualTo(note.id().toString());
        assertThat(event.has("type")).isFalse();
        assertThat(event.get("data").get("title").asString()).isEqualTo("Owners meeting");
        assertThat(event.get("data").get("source").asString()).isEqualTo("CORE");
        assertThat(event.get("data").get("sourceId").asString()).isEqualTo(coreNoteId.toString());
        assertThat(event.get("data").get("area").asString()).isEqualTo("WORK");
        assertThat(event.get("audit").get("version").asLong()).isZero();
    }

    @Test
    void thatANewerVersionOfACoreNoteShouldResultIntoAnUpdatedNote() {
        // given
        var coreNoteId = UUID.randomUUID();
        sendCoreNote(coreNoteId, 0, "Owners meeting", "Roof will be renovated in May");
        awaitRecord(NOTE_TOPIC);

        // when
        sendCoreNote(coreNoteId, 1, "Owners meeting 2026", "Reserve increases by 20 euros");

        // then
        var event = awaitRecord(NOTE_TOPIC);
        var note = noteRepository.findBySourceAndSourceId(NoteSource.CORE, coreNoteId).orElseThrow();
        assertThat(note.title()).isEqualTo("Owners meeting 2026");
        assertThat(note.summary()).isEqualTo("Reserve increases by 20 euros");
        assertThat(note.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreNoteId(coreNoteId).orElseThrow().version()).isEqualTo(1L);
        assertThat(event.get("audit").get("version").asLong()).isEqualTo(1L);
    }

    @Test
    void thatAnOlderOrEqualVersionOfACoreNoteShouldResultIntoAnUnchangedNote() {
        // given
        var coreNoteId = UUID.randomUUID();
        sendCoreNote(coreNoteId, 2, "Owners meeting", "Roof will be renovated in May");
        awaitRecord(NOTE_TOPIC);

        // when
        sendCoreNote(coreNoteId, 2, "Same version", "Reserve increases by 20 euros");
        sendCoreNote(coreNoteId, 1, "Older version", "Reserve increases by 20 euros");
        sendCoreNote(coreNoteId, 3, "Newer version", "Reserve increases by 20 euros");

        // then
        var event = awaitRecord(NOTE_TOPIC);
        assertThat(event.get("data").get("title").asString()).isEqualTo("Newer version");
        var note = noteRepository.findBySourceAndSourceId(NoteSource.CORE, coreNoteId).orElseThrow();
        assertThat(note.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreNoteId(coreNoteId).orElseThrow().version()).isEqualTo(3L);
    }

    @Test
    void thatANewerVersionOfAnEditedNoteShouldResultIntoTheKeptUserChanges() {
        // given
        var coreNoteId = UUID.randomUUID();
        sendCoreNote(coreNoteId, 0, "Owners meeting", "Roof will be renovated in May");
        awaitRecord(NOTE_TOPIC);
        var note = noteRepository.findBySourceAndSourceId(NoteSource.CORE, coreNoteId).orElseThrow();
        noteRepository.save(note.toBuilder().title("Edited by the user").edited(true).build());

        // when
        sendCoreNote(coreNoteId, 1, "Owners meeting 2026", "Reserve increases by 20 euros");

        // then
        await().atMost(TIMEOUT).until(
                () -> projectionRepository.findByCoreNoteId(coreNoteId).orElseThrow().version() == 1L);
        assertThat(noteRepository.findById(note.id())).get().extracting(Note::title).isEqualTo("Edited by the user");
        assertThat(KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(1)).count()).isZero();
    }

    @Test
    void thatACoreNoteWithAProjectShouldResultIntoANoteWithThatProjectUnlessItWasRejected() {
        // given
        var projectId = UUID.randomUUID();
        var rejectedId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, rejectedId, 1, LifeArea.WORK, ProjectStatus.REJECTED));
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 1, LifeArea.WORK, ProjectStatus.ACTIVE));
        var withProject = UUID.randomUUID();
        var withRejected = UUID.randomUUID();

        // when
        sendCoreNote(withProject, 0, "Owners meeting", "Roof", projectId);
        sendCoreNote(withRejected, 0, "Pumpkin soup", "Recipe", rejectedId);

        // then
        await().atMost(TIMEOUT).until(
                () -> noteRepository.findBySourceAndSourceId(NoteSource.CORE, withRejected).isPresent());
        assertThat(noteRepository.findBySourceAndSourceId(NoteSource.CORE, withProject).orElseThrow().projectId())
                .isEqualTo(projectId);
        assertThat(noteRepository.findBySourceAndSourceId(NoteSource.CORE, withRejected).orElseThrow().projectId())
                .isNull();
    }

    @Test
    void thatANewerVersionOfACoreNoteShouldResultIntoTheProjectOfThatVersionUnlessTheNoteWasEdited() {
        // given
        var projectId = UUID.randomUUID();
        var coreNoteId = UUID.randomUUID();
        var editedId = UUID.randomUUID();
        sendCoreNote(coreNoteId, 0, "Owners meeting", "Roof");
        sendCoreNote(editedId, 0, "Pumpkin soup", "Recipe");
        awaitRecords(NOTE_TOPIC, 2);
        var edited = noteRepository.findBySourceAndSourceId(NoteSource.CORE, editedId).orElseThrow();
        noteRepository.save(edited.toBuilder().edited(true).build());

        // when
        sendCoreNote(coreNoteId, 1, "Owners meeting", "Roof", projectId);
        sendCoreNote(editedId, 1, "Pumpkin soup", "Recipe", projectId);

        // then
        await().atMost(TIMEOUT).until(
                () -> projectionRepository.findByCoreNoteId(editedId).orElseThrow().version() == 1L);
        assertThat(noteRepository.findBySourceAndSourceId(NoteSource.CORE, coreNoteId).orElseThrow().projectId())
                .isEqualTo(projectId);
        assertThat(noteRepository.findBySourceAndSourceId(NoteSource.CORE, editedId).orElseThrow().projectId()).isNull();
    }

    @Test
    void thatACoreNoteWithAnEmailOriginShouldResultIntoNoteWithSourceSenderAndSubject() {
        // given
        var coreNoteId = UUID.randomUUID();
        var origin = Map.<String, Object>of("source", "MAIL", "from", "Power company <billing@power.test>", "subject", "Invoice 4711");

        // when
        sendCoreNote(coreNoteId, 0, "Owners meeting", "Roof will be renovated in May", null, origin);

        // then
        var event = awaitRecord(NOTE_TOPIC);
        var note = noteRepository.findBySourceAndSourceId(NoteSource.CORE, coreNoteId).orElseThrow();
        assertThat(note.originSource()).isEqualTo(OriginSource.MAIL);
        assertThat(note.originFrom()).isEqualTo("Power company <billing@power.test>");
        assertThat(note.originSubject()).isEqualTo("Invoice 4711");
        assertThat(event.get("data").get("origin").get("source").asString()).isEqualTo("MAIL");
        assertThat(event.get("data").get("origin").get("from").asString()).isEqualTo("Power company <billing@power.test>");
    }

    @Test
    void thatACoreNoteWithoutOriginShouldResultIntoNoteWithoutOrigin() {
        // given
        var coreNoteId = UUID.randomUUID();

        // when
        sendCoreNote(coreNoteId, 0, "Owners meeting", "Roof will be renovated in May");

        // then
        awaitRecord(NOTE_TOPIC);
        var note = noteRepository.findBySourceAndSourceId(NoteSource.CORE, coreNoteId).orElseThrow();
        assertThat(note.originSource()).isNull();
    }

    @Test
    void thatAnUnreadableCoreNoteShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreNoteId = UUID.randomUUID();

        // when
        coreProducer.send(new ProducerRecord<>(CORE_NOTE_TOPIC, coreNoteId, "no json")).join();

        // then
        var record = awaitRecords(DLT).getFirst();
        assertThat(record).isEqualTo("no json");
        assertThat(projectionRepository.findByCoreNoteId(coreNoteId)).isEmpty();
    }

    @Test
    void thatAFailingCoreNoteShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreNoteId = UUID.randomUUID();

        // when
        sendCoreNote(coreNoteId, 0, null, "Roof will be renovated in May");

        // then
        var event = jsonMapper.readTree(awaitRecords(DLT).getFirst());
        assertThat(event.get("id").asString()).isEqualTo(coreNoteId.toString());
        assertThat(noteRepository.findBySourceAndSourceId(NoteSource.CORE, coreNoteId)).isEmpty();
        assertThat(projectionRepository.findByCoreNoteId(coreNoteId)).isEmpty();
    }

    private void sendCoreNote(UUID coreNoteId, long version, String title, String summary) {
        sendCoreNote(coreNoteId, version, title, summary, null);
    }

    private void sendCoreNote(UUID coreNoteId, long version, String title, String summary, UUID projectId) {
        sendCoreNote(coreNoteId, version, title, summary, projectId, null);
    }

    private void sendCoreNote(UUID coreNoteId, long version, String title, String summary, UUID projectId, Map<String, Object> origin) {
        sendCoreNote(coreNoteId, version, title, summary, projectId, origin, null);
    }

    private void sendCoreNote(UUID coreNoteId, long version, String title, String summary, UUID projectId, Map<String, Object> origin, List<String> tags) {
        var data = new java.util.LinkedHashMap<String, Object>();
        if (tags != null) {
            data.put("tags", tags);
        }
        data.put("title", title);
        data.put("summary", summary);
        var event = new java.util.LinkedHashMap<String, Object>(Map.of(
                "type", "NOTE",
                "id", coreNoteId,
                "area", "WORK",
                "audit", Map.of(
                        "createdDate", "2026-11-26T10:00:00+01:00",
                        "lastModifiedDate", "2026-11-26T10:00:00+01:00",
                        "version", version),
                "data", data));
        if (projectId != null) {
            event.put("projectId", projectId);
        }
        if (origin != null) {
            event.put("origin", origin);
        }
        coreProducer.send(CORE_NOTE_TOPIC, coreNoteId, jsonMapper.writeValueAsString(event)).join();
    }

    private JsonNode awaitRecord(String topic) {
        return jsonMapper.readTree(awaitRecords(topic).getFirst());
    }

    private List<String> awaitRecords(String topic) {
        return awaitRecords(topic, 1);
    }

    private List<String> awaitRecords(String topic, int count) {
        var values = new ArrayList<String>();
        await().atMost(TIMEOUT).until(() -> {
            KafkaTestUtils.getRecords(consumer, Duration.ofMillis(200)).records(topic)
                    .forEach(record -> values.add(record.value()));
            return values.size() >= count;
        });
        return values;
    }

    @Test
    void thatACoreNoteWithTagsShouldResultIntoNoteWithTheNormalizedTagsInItsEvent() {
        // given
        var coreNoteId = UUID.randomUUID();

        // when
        sendCoreNote(coreNoteId, 0, "Owners meeting", "Roof will be renovated in May", null, null, List.of("Tax", " #home ", "tax"));

        // then
        var event = awaitRecord(NOTE_TOPIC);
        var note = noteRepository.findBySourceAndSourceId(NoteSource.CORE, coreNoteId).orElseThrow();
        assertThat(noteTagRepository.findByNoteId(note.id())).extracting(tag -> tag.tag())
                .containsExactlyInAnyOrder("tax", "home");
        assertThat(event.get("data").get("tags")).extracting(tag -> tag.asString()).containsExactly("home", "tax");
    }

    @Test
    void thatANewerVersionOfACoreNoteShouldReplaceTheTagsUnlessTheNoteWasEdited() {
        // given
        var replaced = UUID.randomUUID();
        var edited = UUID.randomUUID();
        sendCoreNote(replaced, 0, "Owners meeting", "Roof will be renovated in May", null, null, List.of("tax"));
        sendCoreNote(edited, 0, "Owners meeting", "Roof will be renovated in May", null, null, List.of("tax"));
        awaitRecords(NOTE_TOPIC, 2);
        var editedNote = noteRepository.findBySourceAndSourceId(NoteSource.CORE, edited).orElseThrow();
        noteRepository.save(editedNote.toBuilder().edited(true).build());

        // when
        sendCoreNote(replaced, 1, "Owners meeting", "Roof will be renovated in May", null, null, List.of("home"));
        sendCoreNote(edited, 1, "Owners meeting", "Roof will be renovated in May", null, null, List.of("home"));

        // then
        awaitRecord(NOTE_TOPIC);
        var replacedNote = noteRepository.findBySourceAndSourceId(NoteSource.CORE, replaced).orElseThrow();
        assertThat(noteTagRepository.findByNoteId(replacedNote.id())).extracting(tag -> tag.tag())
                .containsExactly("home");
        assertThat(noteTagRepository.findByNoteId(editedNote.id())).extracting(tag -> tag.tag())
                .containsExactly("tax");
    }
}
