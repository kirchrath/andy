package de.kirchrath.andy.graph.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The topics of the element services and of andy-project (consumed), each with the retry topic for its failed events,
 * and the dead letter topic of andy-graph.
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(
        String task,
        String taskRetry,
        String note,
        String noteRetry,
        String appointment,
        String appointmentRetry,
        String alert,
        String alertRetry,
        String invoice,
        String invoiceRetry,
        String contract,
        String contractRetry,
        String shoppingItem,
        String shoppingItemRetry,
        String project,
        String projectRetry,
        String dlt) {
}
