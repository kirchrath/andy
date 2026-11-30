package de.kirchrath.andy.core.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param task           tasks of andy-core (published), likewise {@code alert} to {@code note}
 * @param mailEmail      emails of andy-mail (consumed)
 * @param mailEmailRetry retry topic for failed emails of andy-mail
 * @param project        projects of andy-project (consumed)
 * @param projectRetry   retry topic for failed projects of andy-project
 * @param projectProposal proposals of new projects (published)
 * @param taskChanges    tasks of andy-task (consumed, to learn their tags), likewise {@code noteChanges},
 *                       {@code appointmentChanges} and {@code alertChanges}
 * @param elementRetry   retry topic for failed elements of these topics
 * @param dlt            dead letter topic of andy-core
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(
        String task,
        String alert,
        String appointment,
        String invoice,
        String contract,
        String note,
        String mailEmail,
        String mailEmailRetry,
        String project,
        String projectRetry,
        String projectProposal,
        String taskChanges,
        String noteChanges,
        String appointmentChanges,
        String alertChanges,
        String elementRetry,
        String dlt) {
}
