package de.kirchrath.andy.task.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param coreTask      task events of andy-core (consumed)
 * @param coreTaskRetry retry topic for failed task events of andy-core
 * @param dlt           dead letter topic of andy-task
 * @param task          tasks of andy-task (published)
 * @param project       projects of andy-project (consumed)
 * @param projectRetry  retry topic for failed projects of andy-project
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String coreTask, String coreTaskRetry, String dlt, String task,
        String project, String projectRetry) {
}
