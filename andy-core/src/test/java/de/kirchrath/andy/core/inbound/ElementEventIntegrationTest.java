package de.kirchrath.andy.core.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.UUID;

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

import de.kirchrath.andy.core.config.ChatModelTestConfig;
import de.kirchrath.andy.core.config.TestcontainersConfig;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.repository.CoreTagRepository;

@SpringBootTest(properties = {
        "app.classification.interval=1h",
        "app.kafka.retry.retries=1",
        "app.kafka.retry.delay=100ms",
        // A provider exported in the shell (e.g. SPRING_AI_MODEL_CHAT for the stack) must not replace the mock.
        "spring.ai.model.chat=none"})
@Import({TestcontainersConfig.class, ChatModelTestConfig.class})
class ElementEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private CoreTagRepository coreTagRepository;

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
    void thatTheTagsOfEachKindOfElementShouldResultIntoKnownTagsOfItsArea() {
        // when
        send("andy_task_task", "PERSONAL", "\"own task tag\", \"Second\", \"c\", \"d\", \"e\", \"f\", \"g\"");
        send("andy_note_note", "WORK", "\"note-tag\"");
        send("andy_appointment_appointment", "PERSONAL", "\"appointment-tag\"");
        send("andy_alert_alert", "WORK", "\"alert-tag\"");

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(coreTagRepository.existsByAreaAndName(LifeArea.PERSONAL, "own task tag")).isTrue();
            assertThat(coreTagRepository.existsByAreaAndName(LifeArea.PERSONAL, "g")).isTrue();
            assertThat(coreTagRepository.existsByAreaAndName(LifeArea.WORK, "note-tag")).isTrue();
            assertThat(coreTagRepository.existsByAreaAndName(LifeArea.PERSONAL, "appointment-tag")).isTrue();
            assertThat(coreTagRepository.existsByAreaAndName(LifeArea.WORK, "alert-tag")).isTrue();
        });
    }

    private void send(String topic, String area, String tags) {
        var id = UUID.randomUUID();
        var json = """
                {"id": "%s",
                 "audit": {"createdDate": "2026-11-30T10:00:00Z", "lastModifiedDate": "2026-11-30T10:00:00Z", "version": 1},
                 "data": {"area": "%s", "tags": [%s]}}""".formatted(id, area, tags);
        producer.send(topic, id, json).join();
    }
}
