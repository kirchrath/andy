package de.kirchrath.andy.admin.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import de.kirchrath.andy.admin.TestcontainersConfig;
import de.kirchrath.andy.admin.data.entity.Tenant;
import de.kirchrath.andy.admin.data.entity.TenantStatus;
import de.kirchrath.andy.admin.data.repository.TenantRepository;
import de.kirchrath.andy.admin.services.CurrentUser;

@SpringBootTest(properties = {"app.kafka.retry.retries=1", "app.kafka.retry.delay=100ms"})
@Import(TestcontainersConfig.class)
class TenantStatusEventIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String TENANT_STATUS_TOPIC = "andy_tenant_status";
    private static final String DLT = "andy_admin_dlt";
    private static final String USER_HEADER = "andy-user";
    private static final String OWNER = "5f0e8a4c-0000-4000-8000-000000000001";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private TenantRepository tenantRepository;

    private KafkaTemplate<UUID, String> andyProducer;
    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        tenantRepository.deleteAll();
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        andyProducer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                KafkaTestUtils.producerProps(bootstrapServers), new UUIDSerializer(), new StringSerializer()));
        var consumerProps = KafkaTestUtils.consumerProps(bootstrapServers, "test-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        consumer = new DefaultKafkaConsumerFactory<>(consumerProps, new StringDeserializer(), new StringDeserializer())
                .createConsumer();
        consumer.subscribe(List.of(DLT));
        await().atMost(TIMEOUT).until(() -> {
            consumer.poll(Duration.ofMillis(100));
            return !consumer.assignment().isEmpty();
        });
    }

    @AfterEach
    void tearDown() {
        consumer.close();
        andyProducer.destroy();
    }

    @ParameterizedTest
    @CsvSource({
        "READY, PROVISIONING, ACTIVE",
        "FAILED, PROVISIONING, FAILED",
        "FAILED, ACTIVE, FAILED",
        "DELETION_REQUESTED, ACTIVE, DELETION_REQUESTED",
        "DELETED, DELETING, DELETED"
    })
    void thatAStatusOfAndyShouldResultIntoTheNextStatus(String reported, TenantStatus from, TenantStatus to) {
        // given
        var tenant = save(from);

        // when
        sendStatus(tenant.id(), reported);

        // then
        await().atMost(TIMEOUT).untilAsserted(() ->
                assertThat(tenantRepository.findById(tenant.id())).get().extracting(Tenant::status).isEqualTo(to));
    }

    @ParameterizedTest
    @CsvSource({
        "READY, LOCKED",
        "FAILED, DELETION_REQUESTED",
        "DELETED, ACTIVE",
        "DELETION_REQUESTED, LOCKED",
        "DELETION_REQUESTED, DELETING"
    })
    void thatAStatusThatDoesNotFitShouldResultIntoTheSameStatus(String reported, TenantStatus current) {
        // given
        var tenant = save(current);
        var marker = save(TenantStatus.PROVISIONING);

        // when
        sendStatus(tenant.id(), reported);
        sendStatus(marker.id(), "READY");

        // then
        // The topic has a single partition in the test, so once the later marker is processed, the first event was too.
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(tenantRepository.findById(marker.id())).get()
                .extracting(Tenant::status).isEqualTo(TenantStatus.ACTIVE));
        await().during(Duration.ofSeconds(1)).atMost(TIMEOUT).untilAsserted(() ->
                assertThat(tenantRepository.findById(tenant.id())).get().extracting(Tenant::status).isEqualTo(current));
    }

    @Test
    void thatAStatusWithAUserShouldResultIntoAChangeByTheUserAndWithoutOneByTheSystem() {
        // given
        var withUser = save(TenantStatus.PROVISIONING);
        var withoutUser = save(TenantStatus.PROVISIONING);
        var record = new ProducerRecord<>(TENANT_STATUS_TOPIC, withUser.id(), """
                {"id": "%s", "status": "FAILED"}
                """.formatted(withUser.id()));
        record.headers().add(USER_HEADER, OWNER.getBytes(StandardCharsets.UTF_8));

        // when
        andyProducer.send(record).join();
        sendStatus(withoutUser.id(), "FAILED");

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> {
            assertThat(tenantRepository.findById(withUser.id())).get()
                    .extracting(Tenant::status, Tenant::createdBy, Tenant::lastModifiedBy)
                    .containsExactly(TenantStatus.FAILED, CurrentUser.SYSTEM, OWNER);
            assertThat(tenantRepository.findById(withoutUser.id())).get()
                    .extracting(Tenant::status, Tenant::lastModifiedBy)
                    .containsExactly(TenantStatus.FAILED, CurrentUser.SYSTEM);
        });
    }

    @Test
    void thatADeletionRequestOfAnOwnerShouldResultIntoADeletionRequestedByTheOwnerWithTheDeletionDelay() {
        // given
        var tenant = save(TenantStatus.ACTIVE);
        var record = new ProducerRecord<>(TENANT_STATUS_TOPIC, tenant.id(), """
                {"id": "%s", "status": "DELETION_REQUESTED"}
                """.formatted(tenant.id()));
        record.headers().add(USER_HEADER, OWNER.getBytes(StandardCharsets.UTF_8));
        var before = OffsetDateTime.now();

        // when
        andyProducer.send(record).join();

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(tenantRepository.findById(tenant.id())).get()
                .extracting(Tenant::status, Tenant::lastModifiedBy)
                .containsExactly(TenantStatus.DELETION_REQUESTED, OWNER));
        assertThat(tenantRepository.findById(tenant.id()).orElseThrow().deleteAfter())
                .isBetween(before.plusDays(30), OffsetDateTime.now().plusDays(30));
    }

    @Test
    void thatAReadyTenantWhoseOwnerCannotBeSetInKeycloakShouldResultIntoFailed() {
        // given
        var tenant = tenantRepository.save(save(TenantStatus.PROVISIONING).toBuilder().ownerEmail("no e-mail").build());

        // when
        sendStatus(tenant.id(), "READY");

        // then
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(tenantRepository.findById(tenant.id())).get()
                .extracting(Tenant::status).isEqualTo(TenantStatus.FAILED));
    }

    @Test
    void thatAStatusOfAnUnknownTenantShouldResultIntoNoTenant() {
        // given
        var unknown = UUID.randomUUID();

        // when
        sendStatus(unknown, "READY");

        // then
        await().during(Duration.ofSeconds(1)).atMost(TIMEOUT).untilAsserted(() ->
                assertThat(tenantRepository.findById(unknown)).isEmpty());
    }

    @Test
    void thatAnUnreadableStatusShouldResultIntoTheDeadLetterTopicAfterTheRetries() {
        // given
        var id = UUID.randomUUID();

        // when
        andyProducer.send(new ProducerRecord<>(TENANT_STATUS_TOPIC, id, "no json")).join();

        // then
        assertThat(awaitRecords(DLT)).containsExactly("no json");
    }

    private Tenant save(TenantStatus status) {
        return tenantRepository.save(Tenant.builder()
                .name("Club")
                .maxFileSizeBytes(1024)
                .ownerEmail("owner@example.org")
                .status(status)
                .build());
    }

    private void sendStatus(UUID id, String status) {
        var json = """
                {"id": "%s", "status": "%s"}
                """.formatted(id, status);
        andyProducer.send(new ProducerRecord<>(TENANT_STATUS_TOPIC, id, json)).join();
    }

    private List<String> awaitRecords(String topic) {
        var values = new ArrayList<String>();
        await().atMost(TIMEOUT).until(() -> {
            KafkaTestUtils.getRecords(consumer, Duration.ofMillis(200)).records(topic)
                    .forEach(record -> values.add(record.value()));
            return !values.isEmpty();
        });
        return values;
    }
}
