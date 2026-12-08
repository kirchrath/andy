package de.kirchrath.andy.shopping;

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
import de.kirchrath.andy.shopping.data.entity.ShoppingItem;
import de.kirchrath.andy.shopping.data.repository.ShoppingInstructionRepository;
import de.kirchrath.andy.shopping.data.repository.ShoppingItemRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
class AnalysisShoppingEventHandlerIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private ShoppingItemRepository itemRepository;

    @Autowired
    private ShoppingInstructionRepository instructionRepository;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatInstructionsShouldAddAndCheckItemsAndAnInstructionDeliveredTwiceShouldCountOnce() {
        // given
        var add = UUID.randomUUID();
        var addAgain = UUID.randomUUID();
        var check = UUID.randomUUID();
        var unknown = UUID.randomUUID();

        // when
        send(add, instruction(add, "Milch", 2, "ADD"));
        send(add, instruction(add, "Milch", 2, "ADD"));
        send(addAgain, instruction(addAgain, " milch ", 1, "ADD"));
        send(unknown, instruction(unknown, "Brot", 1, "CHECK"));
        send(check, instruction(check, "MILCH", 1, "CHECK"));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(context.callInTenant(tenantId,
                () -> instructionRepository.count())).isEqualTo(4));
        assertThat(context.callInTenant(tenantId, () -> itemRepository.findAll())).singleElement().satisfies(item -> {
            assertThat(item.text()).isEqualTo("Milch");
            assertThat(item.quantity()).isEqualTo(3);
            assertThat(item.checked()).isTrue();
        }).isInstanceOf(ShoppingItem.class);
    }

    private static String instruction(UUID id, String text, int quantity, String action) {
        return """
                {"id": "%s", "inputId": "%s", "triggeredBy": "user-sub", "text": "%s", "quantity": %d, "action": "%s"}"""
                .formatted(id, UUID.randomUUID(), text, quantity, action);
    }

    private void send(UUID key, String json) {
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                        String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));
        var record = new ProducerRecord<>("andy_analysis_shopping", key, json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("andy-user", "user-sub".getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }
}
