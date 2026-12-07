package de.kirchrath.andy.appointment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param appointment the full state of the appointments after every change (published) */
@ConfigurationProperties("app.kafka.topics")
public record AppointmentTopicProperties(String appointment) {
}
