package de.kirchrath.andy.note.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param note the full state of the notes after every change (published) */
@ConfigurationProperties("app.kafka.topics")
public record NoteTopicProperties(String note) {
}
