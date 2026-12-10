package de.kirchrath.andy.invoice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param invoices the path below the topic of the tenant for the signals of changed invoices */
@ConfigurationProperties("app.websocket.paths")
public record InvoicePushProperties(String invoices) {
}
