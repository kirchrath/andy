package de.kirchrath.andy.platform.events;

import de.kirchrath.andy.platform.api.EventPublisher;
import de.kirchrath.andy.platform.api.TenantContext;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import de.kirchrath.andy.platform.config.AndyPlatformAutoConfiguration;

import static org.assertj.core.api.Assertions.assertThat;

/** The server edition: Kafka. */
@Testcontainers
@SpringJUnitConfig(KafkaEventBusContractTest.Config.class)
class KafkaEventBusContractTest extends EventBusContract {

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:4.4.0"));

    @TestConfiguration(proxyBeanMethods = false)
    @EnableKafka
    @ImportAutoConfiguration({
        JacksonAutoConfiguration.class,
        KafkaAutoConfiguration.class,
        AndyPlatformAutoConfiguration.class,
        EventBusAutoConfiguration.class
    })
    static class Config {

        @Bean
        ContractHandlers contractHandlers(TenantContext context) {
            return new ContractHandlers(context);
        }
    }

    @DynamicPropertySource
    static void kafka(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.kafka.consumer.group-id", () -> "contract");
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
}
