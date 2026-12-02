package de.kirchrath.andy.shopping.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param coreShoppingItem      shoppingItem events of andy-core (consumed)
 * @param coreShoppingItemRetry retry topic for failed shoppingItem events of andy-core
 * @param dlt           dead letter topic of andy-shopping
 * @param shoppingItem          shoppingItems of andy-shopping (published)
 * @param project       projects of andy-project (consumed)
 * @param projectRetry  retry topic for failed projects of andy-project
 */
@ConfigurationProperties("app.kafka.topics")
public record TopicProperties(String coreShoppingItem, String coreShoppingItemRetry, String dlt, String shoppingItem,
        String project, String projectRetry) {
}
