package de.kirchrath.andy.kafka.config;

import java.time.Duration;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import de.kirchrath.andy.kafka.data.entity.LifeArea;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * @param pollInterval   delay between two polls of all clusters
 * @param pollTimeout    how long one poll of a cluster waits for messages
 * @param maxValueLength longer message values are cut to this number of characters
 * @param clusters       the foreign clusters by their name; set from the secret {@code kafka_sources_v<n>} in production
 */
@Validated
@ConfigurationProperties("app.sources")
public record SourceProperties(
        Duration pollInterval,
        Duration pollTimeout,
        int maxValueLength,
        Map<String, @Valid Cluster> clusters) {

    /** Topics that end with "dlt". */
    public static final String DEFAULT_TOPIC_PATTERN = ".*dlt$";

    public SourceProperties {
        clusters = clusters == null ? Map.of() : Map.copyOf(clusters);
    }

    /**
     * @param bootstrapServers addresses of the cluster
     * @param area             life area of all alerts of this cluster; required, so no alert lands in an unintended area
     * @param topicPattern     regular expression of the topics that are read, the topics ending with dlt if empty
     * @param properties       Kafka client properties of the cluster, e.g. {@code security.protocol} and {@code sasl.*}
     */
    public record Cluster(
            @NotBlank String bootstrapServers,
            @NotNull LifeArea area,
            String topicPattern,
            Map<String, String> properties) {

        public Cluster {
            topicPattern = topicPattern == null || topicPattern.isBlank() ? DEFAULT_TOPIC_PATTERN : topicPattern;
            properties = properties == null ? Map.of() : Map.copyOf(properties);
        }
    }
}
