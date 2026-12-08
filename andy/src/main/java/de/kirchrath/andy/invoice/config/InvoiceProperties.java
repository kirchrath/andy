package de.kirchrath.andy.invoice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param taskTitle       title of the task to pay an invoice; {@code %s} is the sender
 * @param taskDescription description of that task; {@code %s} is the amount with its currency (the task has none without an amount)
 */
@ConfigurationProperties("app.invoice")
public record InvoiceProperties(String taskTitle, String taskDescription) {
}
