package de.kirchrath.andy.tenant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param globalMigrationLocation the Flyway location of the migrations of the global schema (tenant register)
 * @param migrationLocation       the Flyway location of the migrations of every tenant schema
 */
@ConfigurationProperties("app.tenant")
public record TenantProperties(String globalMigrationLocation, String migrationLocation) {
}
