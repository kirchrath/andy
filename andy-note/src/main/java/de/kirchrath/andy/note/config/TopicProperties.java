package de.kirchrath.andy.note.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param coreNote      note events of andy-core (consumed)
 * @param coreNoteRetry retry topic for failed note events of andy-core
 * @param dlt           dead letter topic of andy-note
 * @param note          notes of andy-note (published)
 * @param project       projects of andy-project (consumed)
 * @param projectRetry  retry topic for failed projects of andy-project
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String coreNote, String coreNoteRetry, String dlt, String note,
        String project, String projectRetry) {
}
