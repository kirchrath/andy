package de.kirchrath.andy.tenant.services;

import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.tenant.config.TenantProperties;

/** Creates, migrates and drops the schemas of the tenants. */
@Component
public class TenantSchemas {

    private static final String SCHEMA_PREFIX = "t_";

    private final DataSource dataSource;
    private final JdbcClient jdbcClient;
    private final TenantProperties properties;

    public TenantSchemas(DataSource dataSource, JdbcClient jdbcClient, TenantProperties properties) {
        this.dataSource = dataSource;
        this.jdbcClient = jdbcClient;
        this.properties = properties;
    }

    /** The name of the schema of a tenant: {@code t_} and its id without hyphens. */
    public String schemaName(UUID tenantId) {
        return SCHEMA_PREFIX + tenantId.toString().replace("-", "");
    }

    /** Creates the schema if needed and applies all pending migrations; a failure is thrown. */
    public void migrate(String schemaName) {
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(schemaName)
                .defaultSchema(schemaName)
                .createSchemas(true)
                .locations(properties.migrationLocation())
                .load()
                .migrate();
    }

    public void drop(String schemaName) {
        // The name is built from a UUID (schemaName), so it cannot carry SQL.
        jdbcClient.sql("DROP SCHEMA IF EXISTS " + schemaName + " CASCADE").update();
    }
}
