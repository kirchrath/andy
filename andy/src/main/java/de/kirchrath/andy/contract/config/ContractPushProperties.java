package de.kirchrath.andy.contract.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param contracts the path below the topic of the tenant for the signals of changed contracts */
@ConfigurationProperties("app.websocket.paths")
public record ContractPushProperties(String contracts) {
}
