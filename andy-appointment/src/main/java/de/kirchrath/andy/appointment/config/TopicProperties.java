package de.kirchrath.andy.appointment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param coreAppointment      appointment events of andy-core (consumed)
 * @param coreAppointmentRetry retry topic for failed appointment events of andy-core
 * @param dlt           dead letter topic of andy-appointment
 * @param appointment          appointments of andy-appointment (published)
 * @param project       projects of andy-project (consumed)
 * @param projectRetry  retry topic for failed projects of andy-project
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String coreAppointment, String coreAppointmentRetry, String dlt, String appointment,
        String project, String projectRetry) {
}
