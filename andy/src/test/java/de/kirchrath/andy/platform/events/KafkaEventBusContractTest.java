package de.kirchrath.andy.platform.events;

import de.kirchrath.andy.platform.api.ActiveTenants;
import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.UUIDDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import de.kirchrath.andy.platform.config.AndyPlatformAutoConfiguration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** The server edition: Kafka. */
@Testcontainers
@SpringJUnitConfig(KafkaEventBusContractTest.Config.class)
class KafkaEventBusContractTest extends EventBusContract {

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:4.4.0"));

    private static final String DLT = "andy_platform_dlt";
    private static final String DEAD_LETTERS = "andy-dead-letters";

    @TestConfiguration(proxyBeanMethods = false)
    @ImportAutoConfiguration({
        JacksonAutoConfiguration.class,
        KafkaAutoConfiguration.class,
        AndyPlatformAutoConfiguration.class,
        EventBusAutoConfiguration.class
    })
    static class Config {

        @Bean
        ActiveTenants activeTenants() {
            return EventBusContract.register();
        }

        @Bean
        ContractHandlers contractHandlers(TenantContext context) {
            return new ContractHandlers(context);
        }
    }

    @DynamicPropertySource
    static void kafka(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("app.kafka.topics.dlt", () -> DLT);
        registry.add("andy.events.retries", () -> "1");
        registry.add("andy.events.retry-delay", () -> "100ms");
        registry.add("spring.kafka.consumer.auto-offset-reset", () -> "earliest");
        registry.add("spring.kafka.consumer.key-deserializer",
                () -> "org.springframework.kafka.support.serializer.ErrorHandlingDeserializer");
        registry.add("spring.kafka.consumer.value-deserializer",
                () -> "org.springframework.kafka.support.serializer.ErrorHandlingDeserializer");
        registry.add("spring.kafka.consumer.properties.spring.deserializer.key.delegate.class",
                () -> "org.apache.kafka.common.serialization.UUIDDeserializer");
        registry.add("spring.kafka.consumer.properties.spring.deserializer.value.delegate.class",
                () -> "org.springframework.kafka.support.serializer.JacksonJsonDeserializer");
        registry.add("spring.kafka.consumer.properties.spring.json.use.type.headers", () -> "false");
        registry.add("spring.kafka.consumer.properties.spring.json.trusted.packages", () -> "*");
        registry.add("spring.kafka.producer.key-serializer", () -> "org.apache.kafka.common.serialization.UUIDSerializer");
        registry.add("spring.kafka.producer.value-serializer",
                () -> "org.springframework.kafka.support.serializer.JacksonJsonSerializer");
        registry.add("spring.kafka.producer.properties.spring.json.add.type.headers", () -> "false");
    }

    @Autowired
    private EventPublisher publisher;

    @Autowired
    private KafkaListenerEndpointRegistry registry;

    @Autowired
    private ContractHandlers handlers;

    @Autowired
    private TenantContext context;

    @Override
    protected EventPublisher publisher() {
        return publisher;
    }

    @Override
    protected ContractHandlers handlers() {
        return handlers;
    }

    @Override
    protected TenantContext context() {
        return context;
    }

    @Test
    void thatTheServerEditionShouldResultIntoTheKafkaEventPublisher() {
        assertThat(publisher).isInstanceOf(KafkaEventPublisher.class);
    }

    @Test
    void thatAnEventThatKeepsFailingShouldResultIntoTheDeadLetterTopicWithItsTenantAfterTheRetryTopic() {
        // given
        var key = UUID.randomUUID();
        var topics = new ArrayList<String>();

        // when
        publish(LOCKED, "contract_b", key, "dead");

        // then
        try (var consumer = new KafkaConsumer<UUID, byte[]>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "dlt-reader",
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"), new UUIDDeserializer(), new ByteArrayDeserializer())) {
            consumer.subscribe(List.of(DLT, "andy_platform_contract_b_retry"));
            await().atMost(Duration.ofSeconds(60)).until(() -> {
                for (var record : consumer.poll(Duration.ofMillis(500))) {
                    var tenant = record.headers().lastHeader("andy-tenant");
                    if (key.equals(record.key()) && tenant != null
                            && LOCKED.toString().equals(new String(tenant.value(), StandardCharsets.UTF_8))) {
                        topics.add(record.topic());
                    }
                }
                return topics.contains(DLT);
            });
        }
        assertThat(topics).containsExactly("andy_platform_contract_b_retry", DLT);
    }

    @Test
    void thatTheHandlersOfAModuleShouldResultIntoTheConsumerGroupOfTheModule() {
        assertThat(registry.getListenerContainers())
                .filteredOn(container -> !DEAD_LETTERS.equals(container.getListenerId()))
                .isNotEmpty()
                .allSatisfy(container -> assertThat(container.getGroupId()).startsWith("andy-platform"));
    }

    @Test
    void thatTheDeadLetterTopicShouldResultIntoOneRunningReaderForTheService() {
        // when
        var readers = registry.getListenerContainers().stream()
                .filter(container -> DEAD_LETTERS.equals(container.getListenerId())
                        || Arrays.asList(container.getContainerProperties().getTopics()).contains(DLT))
                .toList();

        // then
        assertThat(readers).filteredOn(MessageListenerContainer::isRunning)
                .singleElement()
                .satisfies(reader -> {
                    assertThat(reader.getListenerId()).isEqualTo(DEAD_LETTERS);
                    assertThat(reader.getGroupId()).isEqualTo(DEAD_LETTERS);
                });
        assertThat(readers).hasSizeGreaterThan(1);
    }
}
