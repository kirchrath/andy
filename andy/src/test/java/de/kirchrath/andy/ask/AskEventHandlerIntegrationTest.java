package de.kirchrath.andy.ask;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import de.kirchrath.andy.KafkaTestSender;
import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.ask.data.entity.AskItem;
import de.kirchrath.andy.ask.data.entity.AskKind;
import de.kirchrath.andy.ask.data.repository.AskItemRepository;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** The events of the modules arrive through the real handlers and become, change and disappear as items. */
@SpringBootTest
@Import(TestcontainersConfig.class)
class AskEventHandlerIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String AUDIT = "\"audit\": {\"createdDate\": \"2026-03-01T10:00:00Z\", \"lastModifiedDate\": \"2026-03-01T10:00:00Z\","
            + " \"createdBy\": \"x\", \"lastModifiedBy\": \"x\", \"version\": %d}";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private AskItemRepository repository;

    private UUID tenantId;

    @BeforeEach
    void createTenant() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
    }

    private void send(String topic, UUID id, String data, int version) {
        var json = "{\"id\": \"%s\", %s, \"data\": %s}".formatted(id, AUDIT.formatted(version), data);
        KafkaTestSender.send(kafkaConnectionDetails, topic, id, json, tenantId);
    }

    private List<AskItem> items() {
        return context.callInTenant(tenantId, () -> StreamSupport.stream(repository.findAll().spliterator(), false).toList());
    }

    @Test
    void thatEveryKindOfEventShouldResultIntoItsItemAndAGoneElementIntoNone() {
        // given
        var ids = java.util.stream.Stream.generate(UUID::randomUUID).limit(7).toList();

        // when
        send("andy_project_project", ids.get(0), "{\"name\": \"Move\", \"status\": \"ACTIVE\"}", 0);
        send("andy_task_task", ids.get(1), "{\"title\": \"Pack\", \"priority\": \"NORMAL\", \"status\": \"OPEN\", \"source\": \"MANUAL\","
                + " \"edited\": false, \"tags\": [\"home\"]}", 0);
        send("andy_note_note", ids.get(2), "{\"title\": \"Idea\", \"summary\": \"s\", \"status\": \"ACTIVE\", \"source\": \"MANUAL\","
                + " \"edited\": false, \"tags\": []}", 0);
        send("andy_appointment_appointment", ids.get(3), "{\"title\": \"Dentist\", \"start\": \"2099-01-01T09:00:00Z\","
                + " \"allDay\": false, \"status\": \"CANCELLED\", \"source\": \"MANUAL\", \"edited\": false, \"tags\": []}", 0);
        send("andy_contract_contract", ids.get(4), "{\"title\": \"Internet\", \"cancellationDateSetByMember\": false, \"leadWeeks\": 4,"
                + " \"status\": \"ACTIVE\", \"edited\": false, \"deleted\": false}", 0);
        send("andy_invoice_invoice", ids.get(5), "{\"sender\": \"Telekom\", \"status\": \"OPEN\", \"edited\": false, \"deleted\": false}", 0);
        send("andy_invoice_invoice", ids.get(6), "{\"sender\": \"Old\", \"status\": \"OPEN\", \"edited\": false, \"deleted\": false}", 0);

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(items()).extracting(AskItem::kind).containsExactlyInAnyOrder(
                AskKind.PROJECT, AskKind.TASK, AskKind.NOTE, AskKind.APPOINTMENT, AskKind.CONTRACT, AskKind.INVOICE, AskKind.INVOICE));
        assertThat(items()).filteredOn(item -> item.kind() == AskKind.APPOINTMENT).extracting(AskItem::active).containsExactly(false);

        // when
        send("andy_invoice_invoice", ids.get(6), "{\"sender\": \"Old\", \"status\": \"OPEN\", \"edited\": false, \"deleted\": true}", 1);
        send("andy_project_project", ids.get(0), "{\"name\": \"Move\", \"status\": \"ARCHIVED\"}", 1);

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(items()).extracting(AskItem::title).doesNotContain("Old"));
        assertThat(items()).filteredOn(item -> item.kind() == AskKind.PROJECT).extracting(AskItem::active).containsExactly(false);
    }
}
