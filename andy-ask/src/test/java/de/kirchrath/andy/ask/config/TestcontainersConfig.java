package de.kirchrath.andy.ask.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:18.7")).withUrlParam("currentSchema", "andy_ask");
    }

    @Bean
    @ServiceConnection
    KafkaContainer kafkaContainer() {
        return new KafkaContainer(DockerImageName.parse("apache/kafka:4.4.0"));
    }

    @Bean
    DynamicPropertyRegistrar plainKafkaProperties() {
        return registry -> {
            registry.add("spring.kafka.security.protocol", () -> "PLAINTEXT");
            registry.add("spring.kafka.ssl.trust-store-type", () -> "");
            // One provider for both life areas; nothing is sent to it in these tests.
            registry.add("app.ai.providers.test.type", () -> "openai");
            registry.add("app.ai.providers.test.model", () -> "test");
            registry.add("app.ai.providers.test.api-key", () -> "test");
            registry.add("app.ai.areas.PERSONAL", () -> "test");
            registry.add("app.ai.areas.WORK", () -> "test");
        };
    }
}
