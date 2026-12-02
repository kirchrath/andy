package de.kirchrath.andy.invoice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param coreInvoice      invoice events of andy-core (consumed)
 * @param coreInvoiceRetry retry topic for failed invoice events of andy-core
 * @param dlt           dead letter topic of andy-invoice
 * @param invoice          invoices of andy-invoice (published)
 * @param project       projects of andy-project (consumed)
 * @param projectRetry  retry topic for failed projects of andy-project
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String coreInvoice, String coreInvoiceRetry, String dlt, String invoice,
        String project, String projectRetry) {
}
