package de.kirchrath.andy.appointment.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({AppointmentTopicProperties.class, AppointmentPushProperties.class})
public class AppointmentConfig {
}
