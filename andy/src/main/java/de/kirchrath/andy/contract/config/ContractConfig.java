package de.kirchrath.andy.contract.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({ContractTopicProperties.class, ContractPushProperties.class, ContractProperties.class})
public class ContractConfig {
}
