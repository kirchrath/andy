package de.kirchrath.andy.admin.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.UUIDDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.jayway.jsonpath.JsonPath;

import de.kirchrath.andy.admin.TestcontainersConfig;
import de.kirchrath.andy.admin.data.entity.TenantStatus;
import de.kirchrath.andy.admin.data.repository.TenantRepository;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class TenantEventPublisherIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String TENANT_TOPIC = "andy_admin_tenant";
    private static final String USER_HEADER = "andy-user";
    private static final String OPERATOR = "9b2d5c1e-0000-4000-8000-000000000001";
    private static final String OTHER_OPERATOR = "9b2d5c1e-0000-4000-8000-000000000002";

    @Autowired
    private KafkaConnectionDetails kafkaConnectionDetails;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private Consumer<UUID, String> consumer;

    @BeforeEach
    void setUp() {
        tenantRepository.deleteAll();
        var bootstrapServers = String.join(",", kafkaConnectionDetails.getBootstrapServers());
        var consumerProps = KafkaTestUtils.consumerProps(bootstrapServers, "test-" + UUID.randomUUID());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        consumer = new DefaultKafkaConsumerFactory<>(consumerProps, new UUIDDeserializer(), new StringDeserializer())
                .createConsumer();
        consumer.subscribe(List.of(TENANT_TOPIC));
        await().atMost(TIMEOUT).until(() -> {
            consumer.poll(Duration.ofMillis(100));
            return !consumer.assignment().isEmpty();
        });
    }

    @AfterEach
    void tearDown() {
        consumer.close();
    }

    @Test
    void thatCreatingAndLockingATenantShouldResultIntoTheFullStateAfterEachChange() throws Exception {
        // given
        var body = """
                {"name": "Family", "ownerEmail": "owner@example.org", "maxFileSizeBytes": 2048, "ollamaAllowed": true, "note": "Internal"}
                """;
        var created = mockMvc.perform(post("/tenants").with(operator(OPERATOR))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        var id = UUID.fromString(JsonPath.read(created.getResponse().getContentAsString(), "$.id"));
        tenantRepository.save(tenantRepository.findById(id).orElseThrow()
                .withStatus(TenantStatus.ACTIVE));

        // when
        mockMvc.perform(post("/tenants/{id}/lock", id).with(operator(OTHER_OPERATOR))).andExpect(status().isOk());

        // then
        var records = awaitRecords(2);
        assertThat(records).extracting(ConsumerRecord::key).containsOnly(id);
        var first = jsonMapper.readTree(records.get(0).value());
        assertThat(first.get("id").asString()).isEqualTo(id.toString());
        assertThat(first.get("data").get("name").asString()).isEqualTo("Family");
        assertThat(first.get("data").get("maxFileSizeBytes").asLong()).isEqualTo(2048);
        assertThat(first.get("data").get("ollamaAllowed").asBoolean()).isTrue();
        assertThat(first.get("data").get("status").asString()).isEqualTo("PROVISIONING");
        assertThat(first.get("data").has("note")).isFalse();
        assertThat(first.get("audit").get("version").asLong()).isZero();
        assertThat(first.get("audit").get("createdBy").asString()).isEqualTo(OPERATOR);
        assertThat(first.get("audit").get("lastModifiedBy").asString()).isEqualTo(OPERATOR);
        assertThat(userOf(records.get(0))).isEqualTo(OPERATOR);
        var second = jsonMapper.readTree(records.get(1).value());
        assertThat(second.get("data").get("status").asString()).isEqualTo("LOCKED");
        assertThat(second.get("audit").get("version").asLong()).isEqualTo(2);
        assertThat(second.get("audit").get("createdBy").asString()).isEqualTo(OPERATOR);
        assertThat(second.get("audit").get("lastModifiedBy").asString()).isEqualTo(OTHER_OPERATOR);
        assertThat(userOf(records.get(1))).isEqualTo(OTHER_OPERATOR);
    }

    private static RequestPostProcessor operator(String sub) {
        return jwt().jwt(token -> token.subject(sub)).authorities(new SimpleGrantedAuthority("ROLE_operator"));
    }

    private static String userOf(ConsumerRecord<UUID, String> record) {
        var header = record.headers().lastHeader(USER_HEADER);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }

    private List<ConsumerRecord<UUID, String>> awaitRecords(int count) {
        var records = new ArrayList<ConsumerRecord<UUID, String>>();
        await().atMost(TIMEOUT).until(() -> {
            KafkaTestUtils.getRecords(consumer, Duration.ofMillis(200)).records(TENANT_TOPIC).forEach(records::add);
            return records.size() >= count;
        });
        return records;
    }
}
