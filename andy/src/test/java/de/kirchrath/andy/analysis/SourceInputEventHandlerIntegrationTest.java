package de.kirchrath.andy.analysis;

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
import de.kirchrath.andy.analysis.data.entity.Input;
import de.kirchrath.andy.analysis.data.entity.InputStatus;
import de.kirchrath.andy.analysis.data.repository.InputRepository;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
class SourceInputEventHandlerIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private InputRepository inputRepository;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatAnEntryOfASourceDeliveredTwiceOrReadAgainShouldResultIntoOneReceivedInput() {
        // given
        var id = UUID.randomUUID();
        var sourceId = UUID.randomUUID();
        var json = """
                {"id": "%s", "sourceId": "%s", "externalId": "5:7", "from": "Sender <s@andy.test>",
                 "subject": "Invoice", "text": " Text of the mail "}""".formatted(id, sourceId);
        var again = json.replace(id.toString(), UUID.randomUUID().toString());
        var other = """
                {"id": "%s", "sourceId": "%s", "externalId": "5:8", "text": "Other"}"""
                .formatted(UUID.randomUUID(), sourceId);

        // when
        send(id, json);
        send(id, json);
        send(UUID.randomUUID(), again);
        send(UUID.randomUUID(), other);

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(count()).isEqualTo(2));
        var input = context.callInTenant(tenantId, () -> inputRepository.findById(id)).orElseThrow();
        assertThat(input).extracting(Input::sourceId, Input::externalId, Input::originFrom, Input::originSubject,
                Input::text, Input::status)
                .containsExactly(sourceId, "5:7", "Sender <s@andy.test>", "Invoice", "Text of the mail",
                        InputStatus.RECEIVED);
        assertThat(count()).isEqualTo(2);
    }

    private long count() {
        return context.callInTenant(tenantId, () -> inputRepository.count());
    }

    private void send(UUID key, String json) {
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                        String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));
        var record = new ProducerRecord<>("andy_source_input", key, json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("andy-user", "user-sub".getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }
}
