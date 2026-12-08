package de.kirchrath.andy.shopping.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({ShoppingTopicProperties.class, ShoppingPushProperties.class})
public class ShoppingConfig {
}
