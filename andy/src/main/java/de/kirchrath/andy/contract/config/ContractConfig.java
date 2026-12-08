package de.kirchrath.andy.contract.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({ContractTopicProperties.class, ContractPushProperties.class, ContractProperties.class})
public class ContractConfig {
}
