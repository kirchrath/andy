package de.kirchrath.andy.contract.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param contractContract the full state of the contracts after every change (published)
 * @param contractTask     the task to cancel a contract (published to the task module)
 */
@ConfigurationProperties("app.kafka.topics")
public record ContractTopicProperties(String contractContract, String contractTask) {
}
