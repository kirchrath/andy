package de.kirchrath.andy.project.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param project          projects of andy-project (published)
 * @param coreProject      proposals of new projects of andy-core (consumed)
 * @param coreProjectRetry retry topic for failed proposals of andy-core
 * @param dlt              dead letter topic of andy-project
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String project, String coreProject, String coreProjectRetry, String dlt) {
}
