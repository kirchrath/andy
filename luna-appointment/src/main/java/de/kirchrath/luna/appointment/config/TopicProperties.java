package de.kirchrath.luna.appointment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param coreAppointment      appointment events of luna-core (consumed)
 * @param coreAppointmentRetry retry topic for failed appointment events of luna-core
 * @param dlt           dead letter topic of luna-appointment
 * @param appointment          appointments of luna-appointment (published)
 * @param project       projects of luna-project (consumed)
 * @param projectRetry  retry topic for failed projects of luna-project
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String coreAppointment, String coreAppointmentRetry, String dlt, String appointment,
        String project, String projectRetry) {
}
