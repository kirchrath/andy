package de.kirchrath.andy.kafka.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * A second Kafka that plays the foreign cluster. Cluster {@code partner} reads it; cluster {@code broken} has a
 * client setting that Kafka rejects, so it fails at once.
 */
@TestConfiguration(proxyBeanMethods = false)
public class ForeignClusterConfig {

    @Bean
    KafkaContainer foreignKafkaContainer() {
        return new KafkaContainer(DockerImageName.parse("apache/kafka:4.4.0"));
    }

    @Bean
    DynamicPropertyRegistrar foreignClusterProperties(KafkaContainer foreignKafkaContainer) {
        return registry -> {
            registry.add("app.sources.clusters.partner.bootstrap-servers", foreignKafkaContainer::getBootstrapServers);
            registry.add("app.sources.clusters.partner.area", () -> "WORK");
            registry.add("app.sources.clusters.broken.bootstrap-servers", foreignKafkaContainer::getBootstrapServers);
            registry.add("app.sources.clusters.broken.area", () -> "PERSONAL");
            registry.add("app.sources.clusters.broken.properties[security.protocol]", () -> "INVALID");
            registry.add("app.sources.poll-timeout", () -> "500ms");
        };
    }
}
