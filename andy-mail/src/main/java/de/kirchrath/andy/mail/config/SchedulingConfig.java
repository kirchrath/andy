package de.kirchrath.andy.mail.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({MailProperties.class, TopicProperties.class})
public class SchedulingConfig {

    /** The server edition takes the accounts from the configuration; the local edition lets the user set them up. */
    @Bean
    @ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "server", matchIfMissing = true)
    MailSources mailSources(MailProperties mailProperties) {
        return new PropertiesMailSources(mailProperties);
    }
}
