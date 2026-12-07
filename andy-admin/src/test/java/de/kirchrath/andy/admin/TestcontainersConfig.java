package de.kirchrath.andy.admin;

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
        return new PostgreSQLContainer(DockerImageName.parse("postgres:18.7")).withUrlParam("currentSchema", "andy_admin");
    }

    @Bean
    @ServiceConnection
    KafkaContainer kafkaContainer() {
        return new KafkaContainer(DockerImageName.parse("apache/kafka:4.4.0"));
    }

    @Bean(destroyMethod = "stop")
    TestKeycloak testKeycloak() {
        return new TestKeycloak().start();
    }

    @Bean
    DynamicPropertyRegistrar keycloakProperties(TestKeycloak testKeycloak) {
        return registry -> {
            registry.add("app.keycloak.server-url", testKeycloak::serverUrl);
            registry.add("app.keycloak.client-secret", testKeycloak::serviceClientSecret);
        };
    }

    @Bean
    DynamicPropertyRegistrar plainKafkaProperties() {
        return registry -> {
            registry.add("spring.kafka.security.protocol", () -> "PLAINTEXT");
            registry.add("spring.kafka.ssl.trust-store-type", () -> "");
            registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> "http://localhost:1/certs");
        };
    }
}
