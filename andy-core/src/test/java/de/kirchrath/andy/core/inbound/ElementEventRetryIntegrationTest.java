package de.kirchrath.andy.core.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import de.kirchrath.andy.core.config.ChatModelTestConfig;
import de.kirchrath.andy.core.config.TestcontainersConfig;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.repository.CoreTagRepository;
import de.kirchrath.andy.core.dto.alert.AlertEventDto;
import de.kirchrath.andy.core.dto.appointment.AppointmentEventDto;
import de.kirchrath.andy.core.dto.note.NoteEventDto;
import de.kirchrath.andy.core.dto.task.TaskEventDto;
import de.kirchrath.andy.core.services.ElementTagApplicationService;

/** A failed event of an element service must come back to the handler of its own kind, not to that of another one. */
@SpringBootTest(properties = {
        "app.classification.interval=1h",
        "app.kafka.retry.retries=2",
        "app.kafka.retry.delay=200ms",
        "spring.ai.model.chat=none"})
@Import({TestcontainersConfig.class, ChatModelTestConfig.class})
class ElementEventRetryIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(60);

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private CoreTagRepository coreTagRepository;

    @MockitoSpyBean
    private ElementTagApplicationService elementTagApplicationService;

    @MockitoSpyBean
    private ElementEventHandler elementEventHandler;

    private KafkaTemplate<UUID, String> producer;

    @BeforeEach
    void setUp() {
        coreTagRepository.deleteAll();
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                KafkaTestUtils.producerProps(bootstrapServers), new UUIDSerializer(), new StringSerializer()));
    }

    @AfterEach
    void tearDown() {
        producer.destroy();
    }

    @Test
    void thatAnEventThatFailedOnceShouldBeHandledAgainByTheHandlerOfItsOwnKind() {
        // given: the first handling of every event fails
        Set<Object> failedOnce = ConcurrentHashMap.newKeySet();
        doAnswer(invocation -> {
            if (failedOnce.add(invocation.getArgument(1))) {
                throw new IllegalStateException("first attempt fails");
            }
            return invocation.callRealMethod();
        }).when(elementTagApplicationService).learn(any(), any());

        // when
        send("andy_task_task", "PERSONAL", "task-tag");
        send("andy_note_note", "WORK", "note-tag");
        send("andy_appointment_appointment", "PERSONAL", "appointment-tag");
        send("andy_alert_alert", "WORK", "alert-tag");

        // then: all four are learned after the retry ...
        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(coreTagRepository.existsByAreaAndName(LifeArea.PERSONAL, "task-tag")).isTrue();
            assertThat(coreTagRepository.existsByAreaAndName(LifeArea.WORK, "note-tag")).isTrue();
            assertThat(coreTagRepository.existsByAreaAndName(LifeArea.PERSONAL, "appointment-tag")).isTrue();
            assertThat(coreTagRepository.existsByAreaAndName(LifeArea.WORK, "alert-tag")).isTrue();
        });
        // ... each by the handler of its kind: the failure and the retry
        verify(elementEventHandler, times(2)).handle(any(TaskEventDto.class));
        verify(elementEventHandler, times(2)).handle(any(NoteEventDto.class));
        verify(elementEventHandler, times(2)).handle(any(AppointmentEventDto.class));
        verify(elementEventHandler, times(2)).handle(any(AlertEventDto.class));
    }

    private void send(String topic, String area, String tag) {
        var id = UUID.randomUUID();
        var json = """
                {"id": "%s",
                 "audit": {"createdDate": "2026-11-30T10:00:00Z", "lastModifiedDate": "2026-11-30T10:00:00Z", "version": 1},
                 "data": {"area": "%s", "tags": ["%s"]}}""".formatted(id, area, tag);
        producer.send(topic, id, json).join();
    }
}
