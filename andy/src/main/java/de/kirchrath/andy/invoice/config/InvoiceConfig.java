package de.kirchrath.andy.invoice.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({InvoiceTopicProperties.class, InvoicePushProperties.class, InvoiceProperties.class})
public class InvoiceConfig {
}
