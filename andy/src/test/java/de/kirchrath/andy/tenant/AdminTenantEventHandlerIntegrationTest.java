package de.kirchrath.andy.tenant;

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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.TestPropertySource;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.data.entity.Tenant;
import de.kirchrath.andy.tenant.data.entity.TenantState;
import de.kirchrath.andy.tenant.data.repository.TenantRepository;

@SpringBootTest
@Import(TestcontainersConfig.class)
@TestPropertySource(properties = "app.tenant.migration-location=classpath:db/migration/tenant-test")
class AdminTenantEventHandlerIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantContext context;

    @Autowired
    private TenantRepository repository;

    @Test
    void thatATenantOfAndyAdminWithoutTenantHeaderShouldResultIntoAnActiveTenantChangedByTheUserOfTheEvent() {
        // given
        var id = UUID.randomUUID();
        var json = """
                {"id": "%s", "audit": {"createdDate": "2026-12-07T08:00:00Z", "lastModifiedDate": "2026-12-07T08:00:00Z",
                 "createdBy": "operator-sub", "lastModifiedBy": "operator-sub", "version": 0}, "data": {"name": "Family", "maxFileSizeBytes": 1024, "status": "PROVISIONING"}}
                """.formatted(id);
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                        String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));

        // when
        var record = new ProducerRecord<>("andy_admin_tenant", id, json);
        record.headers().add("andy-user", "operator-sub".getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(context.callGlobal(() -> repository.findById(id)))
                .get().extracting(Tenant::status, Tenant::createdBy, Tenant::lastModifiedBy)
                .containsExactly(TenantState.ACTIVE, "operator-sub", "operator-sub"));
    }
}
