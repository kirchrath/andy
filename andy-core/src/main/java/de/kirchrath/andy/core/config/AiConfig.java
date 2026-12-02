package de.kirchrath.andy.core.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** The AI providers and chat clients come from andy-platform; this only adds the settings of the connection test. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AiTestProperties.class)
public class AiConfig {
}
