package de.kirchrath.andy.appointment.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.OffsetDateTime;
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

import de.kirchrath.andy.appointment.config.TestcontainersConfig;
import de.kirchrath.andy.appointment.data.entity.Appointment;
import de.kirchrath.andy.appointment.data.entity.AppointmentSource;
import de.kirchrath.andy.appointment.data.entity.OriginSource;
import de.kirchrath.andy.appointment.data.entity.AppointmentStatus;
import de.kirchrath.andy.appointment.data.entity.LifeArea;
import de.kirchrath.andy.appointment.data.entity.ProjectProjection;
import de.kirchrath.andy.appointment.data.entity.ProjectStatus;
import de.kirchrath.andy.appointment.data.repository.CoreAppointmentProjectionRepository;
import de.kirchrath.andy.appointment.data.repository.AppointmentRepository;
import de.kirchrath.andy.appointment.data.repository.AppointmentTagRepository;
import de.kirchrath.andy.appointment.data.repository.ProjectProjectionRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class CoreAppointmentEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final OffsetDateTime START = OffsetDateTime.parse("2026-12-01T10:00:00+01:00");
    private static final OffsetDateTime END = OffsetDateTime.parse("2026-12-01T11:00:00+01:00");
    private static final String CORE_APPOINTMENT_TOPIC = "andy_core_appointment";
    private static final String APPOINTMENT_TOPIC = "andy_appointment_appointment";
    private static final String DLT = "andy_appointment_dlt";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private AppointmentTagRepository appointmentTagRepository;

    @Autowired
    private CoreAppointmentProjectionRepository projectionRepository;

    @Autowired
    private ProjectProjectionRepository projectProjectionRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private KafkaTemplate<UUID, String> coreProducer;
    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        appointmentTagRepository.deleteAll();
        appointmentRepository.deleteAll();
        projectionRepository.deleteAll();
        projectProjectionRepository.deleteAll();
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        coreProducer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                KafkaTestUtils.producerProps(bootstrapServers), new UUIDSerializer(), new StringSerializer()));
        var consumerProps = KafkaTestUtils.consumerProps(bootstrapServers, "test-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        consumer = new DefaultKafkaConsumerFactory<>(consumerProps, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        consumer.subscribe(List.of(APPOINTMENT_TOPIC, DLT));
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
    void thatANewCoreAppointmentShouldResultIntoAScheduledAppointmentAndAPublishedAppointmentEvent() {
        // given
        var coreAppointmentId = UUID.randomUUID();

        // when
        sendCoreAppointment(coreAppointmentId, 0, "Dentist", "Practice at the market");

        // then
        var event = awaitRecord(APPOINTMENT_TOPIC);
        var appointment = appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, coreAppointmentId).orElseThrow();
        assertThat(appointment.title()).isEqualTo("Dentist");
        assertThat(appointment.location()).isEqualTo("Practice at the market");
        assertThat(appointment.start()).isEqualTo(START);
        assertThat(appointment.end()).isEqualTo(END);
        assertThat(appointment.allDay()).isFalse();
        assertThat(appointment.effectiveEnd()).isEqualTo(END);
        assertThat(appointment.status()).isEqualTo(AppointmentStatus.SCHEDULED);
        assertThat(appointment.edited()).isFalse();
        assertThat(appointment.area()).isEqualTo(LifeArea.WORK);
        assertThat(projectionRepository.findByCoreAppointmentId(coreAppointmentId).orElseThrow().version()).isZero();
        assertThat(event.get("id").asString()).isEqualTo(appointment.id().toString());
        assertThat(event.has("type")).isFalse();
        assertThat(event.get("data").get("title").asString()).isEqualTo("Dentist");
        assertThat(event.get("data").get("source").asString()).isEqualTo("CORE");
        assertThat(event.get("data").get("sourceId").asString()).isEqualTo(coreAppointmentId.toString());
        assertThat(event.get("data").get("area").asString()).isEqualTo("WORK");
        assertThat(event.get("audit").get("version").asLong()).isZero();
    }

    @Test
    void thatANewerVersionOfACoreAppointmentShouldResultIntoAnUpdatedAppointment() {
        // given
        var coreAppointmentId = UUID.randomUUID();
        sendCoreAppointment(coreAppointmentId, 0, "Dentist", "Practice at the market");
        awaitRecord(APPOINTMENT_TOPIC);

        // when
        sendCoreAppointment(coreAppointmentId, 1, "Dentist Dr. Weber", "New practice");

        // then
        var event = awaitRecord(APPOINTMENT_TOPIC);
        var appointment = appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, coreAppointmentId).orElseThrow();
        assertThat(appointment.title()).isEqualTo("Dentist Dr. Weber");
        assertThat(appointment.location()).isEqualTo("New practice");
        assertThat(appointment.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreAppointmentId(coreAppointmentId).orElseThrow().version()).isEqualTo(1L);
        assertThat(event.get("audit").get("version").asLong()).isEqualTo(1L);
    }

    @Test
    void thatAnOlderOrEqualVersionOfACoreAppointmentShouldResultIntoAnUnchangedAppointment() {
        // given
        var coreAppointmentId = UUID.randomUUID();
        sendCoreAppointment(coreAppointmentId, 2, "Dentist", "Practice at the market");
        awaitRecord(APPOINTMENT_TOPIC);

        // when
        sendCoreAppointment(coreAppointmentId, 2, "Same version", "New practice");
        sendCoreAppointment(coreAppointmentId, 1, "Older version", "New practice");
        sendCoreAppointment(coreAppointmentId, 3, "Newer version", "New practice");

        // then
        var event = awaitRecord(APPOINTMENT_TOPIC);
        assertThat(event.get("data").get("title").asString()).isEqualTo("Newer version");
        var appointment = appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, coreAppointmentId).orElseThrow();
        assertThat(appointment.version()).isEqualTo(1L);
        assertThat(projectionRepository.findByCoreAppointmentId(coreAppointmentId).orElseThrow().version()).isEqualTo(3L);
    }

    @Test
    void thatANewerVersionOfAnEditedAppointmentShouldResultIntoTheKeptUserChanges() {
        // given
        var coreAppointmentId = UUID.randomUUID();
        sendCoreAppointment(coreAppointmentId, 0, "Dentist", "Practice at the market");
        awaitRecord(APPOINTMENT_TOPIC);
        var appointment = appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, coreAppointmentId).orElseThrow();
        appointmentRepository.save(appointment.toBuilder().title("Edited by the user").edited(true).build());

        // when
        sendCoreAppointment(coreAppointmentId, 1, "Dentist Dr. Weber", "New practice");

        // then
        await().atMost(TIMEOUT).until(
                () -> projectionRepository.findByCoreAppointmentId(coreAppointmentId).orElseThrow().version() == 1L);
        assertThat(appointmentRepository.findById(appointment.id())).get().extracting(Appointment::title).isEqualTo("Edited by the user");
        assertThat(KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(1)).count()).isZero();
    }

    @Test
    void thatACoreAppointmentWithAProjectShouldResultIntoAppointmentWithThatProjectUnlessItWasRejected() {
        // given
        var projectId = UUID.randomUUID();
        var rejectedId = UUID.randomUUID();
        projectProjectionRepository.save(new ProjectProjection(null, rejectedId, 1, LifeArea.WORK, ProjectStatus.REJECTED));
        projectProjectionRepository.save(new ProjectProjection(null, projectId, 1, LifeArea.WORK, ProjectStatus.ACTIVE));
        var withProject = UUID.randomUUID();
        var withRejected = UUID.randomUUID();

        // when
        sendCoreAppointment(withProject, 0, "Dentist", "Practice at the market", projectId);
        sendCoreAppointment(withRejected, 0, "Dentist", "Practice at the market", rejectedId);

        // then
        await().atMost(TIMEOUT).until(
                () -> appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, withRejected).isPresent());
        assertThat(appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, withProject).orElseThrow().projectId())
                .isEqualTo(projectId);
        assertThat(appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, withRejected).orElseThrow().projectId())
                .isNull();
    }

    @Test
    void thatANewerVersionOfACoreAppointmentShouldResultIntoTheProjectOfThatVersionUnlessTheAppointmentWasEdited() {
        // given
        var projectId = UUID.randomUUID();
        var coreAppointmentId = UUID.randomUUID();
        var editedId = UUID.randomUUID();
        sendCoreAppointment(coreAppointmentId, 0, "Dentist", "Practice at the market");
        sendCoreAppointment(editedId, 0, "Dentist", "Practice at the market");
        awaitRecords(APPOINTMENT_TOPIC, 2);
        var edited = appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, editedId).orElseThrow();
        appointmentRepository.save(edited.toBuilder().edited(true).build());

        // when
        sendCoreAppointment(coreAppointmentId, 1, "Dentist", "Practice at the market", projectId);
        sendCoreAppointment(editedId, 1, "Dentist", "Practice at the market", projectId);

        // then
        await().atMost(TIMEOUT).until(
                () -> projectionRepository.findByCoreAppointmentId(editedId).orElseThrow().version() == 1L);
        assertThat(appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, coreAppointmentId).orElseThrow().projectId())
                .isEqualTo(projectId);
        assertThat(appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, editedId).orElseThrow().projectId())
                .isNull();
    }

    @Test
    void thatACoreAppointmentWithAnEmailOriginShouldResultIntoAppointmentWithSourceSenderAndSubject() {
        // given
        var coreAppointmentId = UUID.randomUUID();
        var origin = Map.<String, Object>of("source", "MAIL", "from", "Power company <billing@power.test>", "subject", "Invoice 4711");

        // when
        sendCoreAppointment(coreAppointmentId, 0, "Dentist", "Practice at the market", null, origin);

        // then
        var event = awaitRecord(APPOINTMENT_TOPIC);
        var appointment = appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, coreAppointmentId).orElseThrow();
        assertThat(appointment.originSource()).isEqualTo(OriginSource.MAIL);
        assertThat(appointment.originFrom()).isEqualTo("Power company <billing@power.test>");
        assertThat(appointment.originSubject()).isEqualTo("Invoice 4711");
        assertThat(event.get("data").get("origin").get("source").asString()).isEqualTo("MAIL");
        assertThat(event.get("data").get("origin").get("from").asString()).isEqualTo("Power company <billing@power.test>");
    }

    @Test
    void thatACoreAppointmentWithoutOriginShouldResultIntoAppointmentWithoutOrigin() {
        // given
        var coreAppointmentId = UUID.randomUUID();

        // when
        sendCoreAppointment(coreAppointmentId, 0, "Dentist", "Practice at the market");

        // then
        awaitRecord(APPOINTMENT_TOPIC);
        var appointment = appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, coreAppointmentId).orElseThrow();
        assertThat(appointment.originSource()).isNull();
    }

    @Test
    void thatAnUnreadableCoreAppointmentShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreAppointmentId = UUID.randomUUID();

        // when
        coreProducer.send(new ProducerRecord<>(CORE_APPOINTMENT_TOPIC, coreAppointmentId, "no json")).join();

        // then
        var record = awaitRecords(DLT).getFirst();
        assertThat(record).isEqualTo("no json");
        assertThat(projectionRepository.findByCoreAppointmentId(coreAppointmentId)).isEmpty();
    }

    @Test
    void thatAFailingCoreAppointmentShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var coreAppointmentId = UUID.randomUUID();

        // when
        sendCoreAppointment(coreAppointmentId, 0, null, "Practice at the market");

        // then
        var event = jsonMapper.readTree(awaitRecords(DLT).getFirst());
        assertThat(event.get("id").asString()).isEqualTo(coreAppointmentId.toString());
        assertThat(appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, coreAppointmentId)).isEmpty();
        assertThat(projectionRepository.findByCoreAppointmentId(coreAppointmentId)).isEmpty();
    }

    private void sendCoreAppointment(UUID coreAppointmentId, long version, String title, String location) {
        sendCoreAppointment(coreAppointmentId, version, title, location, null);
    }

    private void sendCoreAppointment(UUID coreAppointmentId, long version, String title, String location, UUID projectId) {
        sendCoreAppointment(coreAppointmentId, version, title, location, projectId, null);
    }

    private void sendCoreAppointment(UUID coreAppointmentId, long version, String title, String location, UUID projectId, Map<String, Object> origin) {
        sendCoreAppointment(coreAppointmentId, version, title, location, projectId, origin, null);
    }

    private void sendCoreAppointment(UUID coreAppointmentId, long version, String title, String location, UUID projectId, Map<String, Object> origin, List<String> tags) {
        var data = new java.util.LinkedHashMap<String, Object>();
        if (tags != null) {
            data.put("tags", tags);
        }
        data.put("title", title);
        data.put("start", START.toString());
        data.put("end", END.toString());
        data.put("allDay", false);
        data.put("location", location);
        var event = new java.util.LinkedHashMap<String, Object>(Map.of(
                "type", "APPOINTMENT",
                "id", coreAppointmentId,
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
        coreProducer.send(CORE_APPOINTMENT_TOPIC, coreAppointmentId, jsonMapper.writeValueAsString(event)).join();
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
    void thatACoreAppointmentWithTagsShouldResultIntoAppointmentWithTheNormalizedTagsInItsEvent() {
        // given
        var coreAppointmentId = UUID.randomUUID();

        // when
        sendCoreAppointment(coreAppointmentId, 0, "Dentist", "Practice at the market", null, null, List.of("Tax", " #home ", "tax"));

        // then
        var event = awaitRecord(APPOINTMENT_TOPIC);
        var appointment = appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, coreAppointmentId).orElseThrow();
        assertThat(appointmentTagRepository.findByAppointmentId(appointment.id())).extracting(tag -> tag.tag())
                .containsExactlyInAnyOrder("tax", "home");
        assertThat(event.get("data").get("tags")).extracting(tag -> tag.asString()).containsExactly("home", "tax");
    }

    @Test
    void thatANewerVersionOfACoreAppointmentShouldReplaceTheTagsUnlessTheAppointmentWasEdited() {
        // given
        var replaced = UUID.randomUUID();
        var edited = UUID.randomUUID();
        sendCoreAppointment(replaced, 0, "Dentist", "Practice at the market", null, null, List.of("tax"));
        sendCoreAppointment(edited, 0, "Dentist", "Practice at the market", null, null, List.of("tax"));
        awaitRecords(APPOINTMENT_TOPIC, 2);
        var editedAppointment = appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, edited).orElseThrow();
        appointmentRepository.save(editedAppointment.toBuilder().edited(true).build());

        // when
        sendCoreAppointment(replaced, 1, "Dentist", "Practice at the market", null, null, List.of("home"));
        sendCoreAppointment(edited, 1, "Dentist", "Practice at the market", null, null, List.of("home"));

        // then
        awaitRecord(APPOINTMENT_TOPIC);
        var replacedAppointment = appointmentRepository.findBySourceAndSourceId(AppointmentSource.CORE, replaced).orElseThrow();
        assertThat(appointmentTagRepository.findByAppointmentId(replacedAppointment.id())).extracting(tag -> tag.tag())
                .containsExactly("home");
        assertThat(appointmentTagRepository.findByAppointmentId(editedAppointment.id())).extracting(tag -> tag.tag())
                .containsExactly("tax");
    }
}
