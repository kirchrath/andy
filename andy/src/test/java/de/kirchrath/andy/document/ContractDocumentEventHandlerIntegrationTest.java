package de.kirchrath.andy.document;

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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.document.data.repository.DocumentRepository;
import de.kirchrath.andy.document.dto.DocumentOwnerTypeDto;
import de.kirchrath.andy.document.services.DocumentApplicationService;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
class ContractDocumentEventHandlerIntegrationTest {

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private DocumentApplicationService documentService;

    @Autowired
    private DocumentRepository repository;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    private void send(UUID id, boolean deleted) {
        var json = """
                {"id": "%s", "audit": {"createdDate": "2026-01-01T00:00:00Z", "lastModifiedDate": "2026-01-01T00:00:00Z", "createdBy": "x",
                "lastModifiedBy": "x", "version": 0}, "data": {"title": "Internet", "cancellationDateSetByMember": false, "leadWeeks": 4,
                "status": "ACTIVE", "edited": false, "deleted": %s}}""".formatted(id, deleted);
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                        String.join(",", kafkaConnectionDetails.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));
        var record = new ProducerRecord<>("andy_contract_contract", id, json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }

    @Test
    void thatTheFilesOfAContractShouldGoWithItButNotWithAnotherOneOrAChange() {
        // given
        var contract = UUID.randomUUID();
        var other = UUID.randomUUID();
        context.runInTenant(tenantId, () -> {
            documentService.addDocument(DocumentOwnerTypeDto.CONTRACT, contract, "a.pdf", "application/pdf", new byte[] {1});
            documentService.addDocument(DocumentOwnerTypeDto.CONTRACT, other, "b.pdf", "application/pdf", new byte[] {2});
            documentService.addDocument(DocumentOwnerTypeDto.INVOICE, contract, "c.pdf", "application/pdf", new byte[] {3});
        });

        // when
        send(contract, false);
        send(contract, true);

        // then
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(context.callInTenant(tenantId,
                () -> repository.findAll())).extracting("fileName").containsExactlyInAnyOrder("b.pdf", "c.pdf"));
    }
}
