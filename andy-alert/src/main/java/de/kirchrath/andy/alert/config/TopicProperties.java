package de.kirchrath.andy.alert.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param coreAlert      alert events of andy-core (consumed)
 * @param coreAlertRetry retry topic for failed alert events of andy-core
 * @param dlt           dead letter topic of andy-alert
 * @param alert          alerts of andy-alert (published)
 * @param project       projects of andy-project (consumed)
 * @param projectRetry  retry topic for failed projects of andy-project
 * @param kafkaAlert      messages of foreign dead letter topics of andy-kafka (consumed)
 * @param kafkaAlertRetry retry topic for failed messages of andy-kafka
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String coreAlert, String coreAlertRetry, String dlt, String alert,
        String project, String projectRetry, String kafkaAlert, String kafkaAlertRetry) {
}
