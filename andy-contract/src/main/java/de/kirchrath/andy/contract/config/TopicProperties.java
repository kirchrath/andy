package de.kirchrath.andy.contract.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param coreContract      contract events of andy-core (consumed)
 * @param coreContractRetry retry topic for failed contract events of andy-core
 * @param dlt           dead letter topic of andy-contract
 * @param contract          contracts of andy-contract (published)
 * @param project       projects of andy-project (consumed)
 * @param projectRetry  retry topic for failed projects of andy-project
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String coreContract, String coreContractRetry, String dlt, String contract,
        String project, String projectRetry) {
}
