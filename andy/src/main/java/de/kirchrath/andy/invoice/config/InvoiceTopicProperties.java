package de.kirchrath.andy.invoice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param invoiceInvoice the full state of the invoices after every change (published)
 * @param invoiceTask    the task to pay an invoice (published to the task module)
 */
@ConfigurationProperties("app.kafka.topics")
public record InvoiceTopicProperties(String invoiceInvoice, String invoiceTask) {
}
