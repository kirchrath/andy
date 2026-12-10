package de.kirchrath.andy.contract;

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
import de.kirchrath.andy.contract.data.entity.ContractStatus;
import de.kirchrath.andy.contract.data.entity.NoticeUnit;
import de.kirchrath.andy.contract.data.repository.ContractRepository;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
class AnalysisContractEventHandlerIntegrationTest {

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private ContractRepository repository;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    @Test
    void thatAFoundContractShouldBeCreatedOnceAndOwnedByTheMemberWhoTriggeredIt() {
        // given
        var id = UUID.randomUUID();
        var json = """
                {"id": "%s", "inputId": "%s", "triggeredBy": "user-sub", "provider": "Telekom", "title": "Internet",
                 "startDate": "2026-01-01", "durationMonths": 24, "noticeAmount": 3, "noticeUnit": "MONTHS",
                 "costAmount": 29.99, "costCurrency": "EUR", "costInterval": "MONTHLY"}"""
                .formatted(id, UUID.randomUUID());

        // when
        send(id, json);
        send(id, json.replace("Internet", "Changed"));

        // then
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(context.callInTenant(tenantId,
                () -> repository.findById(id))).isPresent());
        var guard = UUID.randomUUID();
        send(guard, "{\"id\": \"%s\", \"inputId\": \"%s\", \"triggeredBy\": \"user-sub\", \"title\": \"Guard\"}".formatted(guard, guard));
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(context.callInTenant(tenantId,
                () -> repository.findById(guard))).isPresent());
        assertThat(context.callInTenant(tenantId, () -> repository.findById(id).orElseThrow())).satisfies(contract -> {
            assertThat(contract.title()).isEqualTo("Internet");
            assertThat(contract.provider()).isEqualTo("Telekom");
            assertThat(contract.noticeUnit()).isEqualTo(NoticeUnit.MONTHS);
            assertThat(contract.durationMonths()).isEqualTo(24);
            assertThat(contract.status()).isEqualTo(ContractStatus.ACTIVE);
            assertThat(contract.triggeredBy()).isEqualTo("user-sub");
            assertThat(contract.leadWeeks()).isEqualTo(4);
            assertThat(contract.edited()).isFalse();
        });
    }

    private void send(UUID key, String json) {
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                        String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));
        var record = new ProducerRecord<>("andy_analysis_contract", key, json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("andy-user", "user-sub".getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }
}
