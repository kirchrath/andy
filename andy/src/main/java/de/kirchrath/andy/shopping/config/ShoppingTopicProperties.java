package de.kirchrath.andy.shopping.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param shoppingItem the full state of the items after every change (published) */
@ConfigurationProperties("app.kafka.topics")
public record ShoppingTopicProperties(String shoppingItem) {
}
