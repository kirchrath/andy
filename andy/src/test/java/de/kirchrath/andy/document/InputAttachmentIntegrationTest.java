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
import org.springframework.jdbc.core.simple.JdbcClient;

import de.kirchrath.andy.KafkaTestSender;
import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.document.data.entity.Document;
import de.kirchrath.andy.document.data.repository.DocumentRepository;
import de.kirchrath.andy.document.dto.DocumentOwnerTypeDto;
import de.kirchrath.andy.document.services.DocumentApplicationService;
import de.kirchrath.andy.platform.api.InputAttachments;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** The PDF files of an email wait for the input, go to the invoice or contract that came out of it or are removed. */
@SpringBootTest
@Import(TestcontainersConfig.class)
class InputAttachmentIntegrationTest {

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private InputAttachments attachments;

    @Autowired
    private DocumentApplicationService documentService;

    @Autowired
    private DocumentRepository repository;

    @Autowired
    private JdbcClient jdbcClient;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    private java.util.List<Document> documents() {
        return context.callInTenant(tenantId, () -> repository.findAll());
    }

    @Test
    void thatAnEmptyTooLargeOrKnownFileShouldBeIgnoredAndTheLimitOfTheTenantTold() {
        // given
        var input = UUID.randomUUID();

        // when
        context.runInTenant(tenantId, () -> {
            attachments.add(input, "a.pdf", new byte[] {1, 2});
            attachments.add(input, "a.pdf", new byte[] {3, 4});
            attachments.add(input, "empty.pdf", new byte[0]);
            attachments.add(input, "big.pdf", new byte[(int) attachments.maxSize() + 1]);
            attachments.add(input, "a.pdf", new byte[] {5});
        });

        // then
        assertThat(documents()).extracting(Document::fileName, Document::size, Document::contentType)
                .containsExactlyInAnyOrder(org.assertj.core.api.Assertions.tuple("a.pdf", 2L, "application/pdf"),
                        org.assertj.core.api.Assertions.tuple("a.pdf", 1L, "application/pdf"));
        assertThat(context.callInTenant(tenantId, attachments::maxSize)).isEqualTo(10L * 1024 * 1024);
    }

    @Test
    void thatTheFilesOfAnInputShouldGoToTheInvoiceThatCameOutOfItAndNotOthers() {
        // given
        var input = UUID.randomUUID();
        var invoice = UUID.randomUUID();
        context.runInTenant(tenantId, () -> {
            attachments.add(input, "a.pdf", new byte[] {1});
            attachments.add(UUID.randomUUID(), "other.pdf", new byte[] {2});
        });

        // when
        KafkaTestSender.send(kafkaConnectionDetails, "andy_analysis_invoice", invoice, """
                {"id": "%s", "inputId": "%s", "triggeredBy": "user", "sender": "Telekom"}""".formatted(invoice, input), tenantId);

        // then
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(documents())
                .filteredOn(document -> document.ownerId().equals(invoice)).extracting(Document::fileName).containsExactly("a.pdf"));
        assertThat(context.callInTenant(tenantId, () -> documentService.listDocuments(DocumentOwnerTypeDto.INVOICE, invoice).items()))
                .hasSize(1);
        assertThat(documents()).hasSize(2);
    }

    @Test
    void thatTheFilesOfAnInputShouldGoToTheContractThatCameOutOfIt() {
        // given
        var input = UUID.randomUUID();
        var contract = UUID.randomUUID();
        context.runInTenant(tenantId, () -> attachments.add(input, "contract.pdf", new byte[] {1}));

        // when
        KafkaTestSender.send(kafkaConnectionDetails, "andy_analysis_contract", contract, """
                {"id": "%s", "inputId": "%s", "triggeredBy": "user", "title": "Internet"}""".formatted(contract, input), tenantId);

        // then
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(context.callInTenant(tenantId,
                () -> documentService.listDocuments(DocumentOwnerTypeDto.CONTRACT, contract).items())).hasSize(1));
    }

    @Test
    void thatOnlyFilesThatWaitedLongerThanTheRetentionShouldBeRemoved() {
        // given
        var input = UUID.randomUUID();
        var invoice = UUID.randomUUID();
        context.runInTenant(tenantId, () -> {
            attachments.add(input, "old.pdf", new byte[] {1});
            attachments.add(input, "new.pdf", new byte[] {2});
            documentService.addDocument(DocumentOwnerTypeDto.INVOICE, invoice, "invoice.pdf", "application/pdf", new byte[] {3});
            jdbcClient.sql("UPDATE document SET created_date = now() - interval '15 days'").update();
            jdbcClient.sql("UPDATE document SET created_date = now() WHERE file_name = 'new.pdf'").update();
        });

        // when
        context.runInTenant(tenantId, documentService::removeExpiredInputAttachments);

        // then
        assertThat(documents()).extracting(Document::fileName).containsExactlyInAnyOrder("new.pdf", "invoice.pdf");
    }
}
