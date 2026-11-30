package de.kirchrath.andy.platform.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/** Registers what every Andy service shares; added automatically by the dependency on andy-platform. */
@AutoConfiguration
@EnableConfigurationProperties(AndyProperties.class)
public class AndyPlatformAutoConfiguration {
}
