package de.kirchrath.andy.note.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({NoteTopicProperties.class, NotePushProperties.class})
public class NoteConfig {
}
