package de.kirchrath.andy.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.UUID;
import java.util.function.Predicate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import de.kirchrath.andy.KafkaTestSender;
import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.InvoiceStatus;
import de.kirchrath.andy.invoice.data.repository.InvoiceRepository;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.task.data.entity.Task;
import de.kirchrath.andy.task.data.entity.TaskSource;
import de.kirchrath.andy.task.data.repository.TaskRepository;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

@SpringBootTest
@Import(TestcontainersConfig.class)
class InvoiceEventHandlersIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private InvoiceRepository repository;

    @Autowired
    private TaskRepository taskRepository;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    private void send(String topic, UUID key, String json) {
        KafkaTestSender.send(kafkaConnectionDetails, topic, key, json, tenantId);
    }

    private Invoice save(UUID id, InvoiceStatus status, UUID contractId) {
        return context.callInTenant(tenantId, () -> repository.save(Invoice.builder().id(id).sender("Telekom").status(status)
                .contractId(contractId).amount(BigDecimal.ONE).build()));
    }

    private Invoice invoice(UUID id) {
        return context.callInTenant(tenantId, () -> repository.findById(id).orElse(null));
    }

    private void awaitInvoice(UUID id, Predicate<Invoice> condition) {
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(invoice(id)).matches(invoice -> invoice != null && condition.test(invoice)));
    }

    private static String taskEvent(UUID invoiceId, String source, String status) {
        return """
                {"id": "%s", "audit": {"createdDate": "2026-01-01T00:00:00Z", "lastModifiedDate": "2026-01-01T00:00:00Z",
                 "createdBy": "x", "lastModifiedBy": "x", "version": 0},
                 "data": {"title": "Pay", "priority": "NORMAL", "status": "%s", "source": "%s", "sourceId": "%s", "edited": false,
                 "tags": []}}""".formatted(UUID.randomUUID(), status, source, invoiceId);
    }

    @Test
    void thatACompletedTaskShouldPayTheInvoiceAndAReopenedOneShouldOpenItAgainButNeverTouchOtherInvoicesOrTasks() {
        // given
        var open = UUID.randomUUID();
        var cancelled = UUID.randomUUID();
        var other = UUID.randomUUID();
        save(open, InvoiceStatus.OPEN, null);
        save(cancelled, InvoiceStatus.CANCELLED, null);
        save(other, InvoiceStatus.OPEN, null);

        // when
        send("andy_task_task", UUID.randomUUID(), taskEvent(open, "INVOICE", "DONE"));
        send("andy_task_task", UUID.randomUUID(), taskEvent(cancelled, "INVOICE", "DONE"));
        send("andy_task_task", UUID.randomUUID(), taskEvent(cancelled, "INVOICE", "OPEN"));
        send("andy_task_task", UUID.randomUUID(), taskEvent(other, "CONTRACT", "DONE"));
        send("andy_task_task", UUID.randomUUID(), taskEvent(UUID.randomUUID(), "INVOICE", "DONE"));

        // then
        awaitInvoice(open, invoice -> invoice.status() == InvoiceStatus.PAID);
        assertThat(invoice(open).paidDate()).isEqualTo(LocalDate.now());
        send("andy_task_task", UUID.randomUUID(), taskEvent(open, "INVOICE", "OPEN"));
        awaitInvoice(open, invoice -> invoice.status() == InvoiceStatus.OPEN);
        assertThat(invoice(open).paidDate()).isNull();
        assertThat(invoice(cancelled).status()).isEqualTo(InvoiceStatus.CANCELLED);
        assertThat(invoice(other).status()).isEqualTo(InvoiceStatus.OPEN);
    }

    @Test
    void thatARemovedContractShouldBeRemovedFromItsInvoices() {
        // given
        var contract = UUID.randomUUID();
        var other = UUID.randomUUID();
        var withContract = UUID.randomUUID();
        var withOther = UUID.randomUUID();
        save(withContract, InvoiceStatus.OPEN, contract);
        save(withOther, InvoiceStatus.OPEN, other);

        // when
        send("andy_contract_contract", contract, contractEvent(contract, false));
        send("andy_contract_contract", contract, contractEvent(contract, true));

        // then
        awaitInvoice(withContract, invoice -> invoice.contractId() == null);
        assertThat(invoice(withOther).contractId()).isEqualTo(other);
    }

    private static String contractEvent(UUID id, boolean deleted) {
        return """
                {"id": "%s", "audit": {"createdDate": "2026-01-01T00:00:00Z", "lastModifiedDate": "2026-01-01T00:00:00Z",
                 "createdBy": "x", "lastModifiedBy": "x", "version": 0},
                 "data": {"title": "Internet", "cancellationDateSetByMember": false, "leadWeeks": 4, "status": "ACTIVE", "edited": false,
                 "deleted": %s}}""".formatted(id, deleted);
    }

    @Test
    void thatAFoundInvoiceShouldBeCreatedOnceAndOwnedByTheMemberWhoTriggeredIt() {
        // given
        var id = UUID.randomUUID();
        var json = """
                {"id": "%s", "inputId": "%s", "triggeredBy": "user-sub", "sender": "Telekom", "invoiceNumber": "R-1", "amount": 59.90,
                 "currency": "EUR", "invoiceDate": "2026-01-01", "dueDate": "2026-01-15"}""".formatted(id, UUID.randomUUID());

        // when
        send("andy_analysis_invoice", id, json);
        send("andy_analysis_invoice", id, json.replace("Telekom", "Changed"));

        // then
        awaitInvoice(id, invoice -> true);
        var guard = UUID.randomUUID();
        send("andy_analysis_invoice", guard, "{\"id\": \"%s\", \"inputId\": \"%s\", \"triggeredBy\": \"user-sub\", \"sender\": \"Guard\"}"
                .formatted(guard, guard));
        awaitInvoice(guard, invoice -> true);
        assertThat(invoice(id)).satisfies(invoice -> {
            assertThat(invoice.sender()).isEqualTo("Telekom");
            assertThat(invoice.amount()).isEqualByComparingTo("59.90");
            assertThat(invoice.dueDate()).isEqualTo(LocalDate.of(2026, 1, 15));
            assertThat(invoice.status()).isEqualTo(InvoiceStatus.OPEN);
            assertThat(invoice.triggeredBy()).isEqualTo("user-sub");
            assertThat(invoice.edited()).isFalse();
        });
    }

    @Test
    void thatTheTaskToPayAnInvoiceShouldBeCreatedAsATaskOfTheInvoice() {
        // given
        var taskId = UUID.randomUUID();
        var invoiceId = UUID.randomUUID();

        // when
        send("andy_invoice_task", taskId, """
                {"id": "%s", "sourceId": "%s", "triggeredBy": "user-sub", "title": "Rechnung bezahlen: Telekom",
                 "dueDate": "2030-01-15T00:00:00Z", "closed": false}""".formatted(taskId, invoiceId));

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(context.callInTenant(tenantId,
                () -> taskRepository.findById(taskId))).isPresent());
        assertThat(context.callInTenant(tenantId, () -> taskRepository.findById(taskId).orElseThrow())).satisfies((Task task) -> {
            assertThat(task.source()).isEqualTo(TaskSource.INVOICE);
            assertThat(task.sourceId()).isEqualTo(invoiceId);
            assertThat(task.triggeredBy()).isEqualTo("user-sub");
        });
    }
}
