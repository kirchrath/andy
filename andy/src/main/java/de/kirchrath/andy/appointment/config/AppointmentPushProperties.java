package de.kirchrath.andy.appointment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param appointments the path below the topic of the tenant for the signals of changed appointments */
@ConfigurationProperties("app.websocket.paths")
public record AppointmentPushProperties(String appointments) {
}
