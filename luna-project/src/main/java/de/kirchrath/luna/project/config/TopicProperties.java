package de.kirchrath.luna.project.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param project          projects of luna-project (published)
 * @param coreProject      proposals of new projects of luna-core (consumed)
 * @param coreProjectRetry retry topic for failed proposals of luna-core
 * @param dlt              dead letter topic of luna-project
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String project, String coreProject, String coreProjectRetry, String dlt) {
}
