package de.kirchrath.andy.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import de.kirchrath.andy.KafkaTestSender;
import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.document.data.repository.DocumentRepository;
import de.kirchrath.andy.document.dto.DocumentOwnerTypeDto;
import de.kirchrath.andy.document.services.DocumentApplicationService;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
class InvoiceDocumentEventHandlerIntegrationTest {

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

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
        KafkaTestSender.send(kafkaConnectionDetails, "andy_invoice_invoice", id, """
                {"id": "%s", "audit": {"createdDate": "2026-01-01T00:00:00Z", "lastModifiedDate": "2026-01-01T00:00:00Z",
                 "createdBy": "x", "lastModifiedBy": "x", "version": 0},
                 "data": {"sender": "Telekom", "status": "OPEN", "edited": false, "deleted": %s}}""".formatted(id, deleted), tenantId);
    }

    @Test
    void thatTheFilesOfAnInvoiceShouldGoWithItButNotThoseOfAContractWithTheSameId() {
        // given
        var id = UUID.randomUUID();
        context.runInTenant(tenantId, () -> {
            documentService.addDocument(DocumentOwnerTypeDto.INVOICE, id, "a.pdf", "application/pdf", new byte[] {1});
            documentService.addDocument(DocumentOwnerTypeDto.CONTRACT, id, "b.pdf", "application/pdf", new byte[] {2});
        });

        // when
        send(id, false);
        send(id, true);

        // then
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(context.callInTenant(tenantId,
                () -> repository.findAll())).extracting("fileName").containsExactly("b.pdf"));
    }
}
