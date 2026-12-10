package de.kirchrath.andy.tenant.services;

import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.config.TenantProperties;

/** Creates, migrates and drops the schemas: the global one of the register and one per tenant. */
@Component
public class TenantSchemas {

    private final DataSource dataSource;
    private final JdbcClient jdbcClient;
    private final TenantProperties properties;
    private final TenantContext context;

    public TenantSchemas(DataSource dataSource, JdbcClient jdbcClient, TenantProperties properties, TenantContext context) {
        this.dataSource = dataSource;
        this.jdbcClient = jdbcClient;
        this.properties = properties;
        this.context = context;
    }

    public String schemaName(UUID tenantId) {
        return context.schemaOf(tenantId);
    }

    /** Brings the global schema (register of the tenants) up to date. */
    public void migrateGlobal() {
        migrate(context.globalSchema(), properties.globalMigrationLocation());
    }

    /** Creates the schema of a tenant if needed and applies all pending migrations; a failure is thrown. */
    public void migrate(String schemaName) {
        migrate(schemaName, properties.migrationLocation());
    }

    public void drop(String schemaName) {
        // The name is built from a UUID (schemaName), so it cannot carry SQL.
        jdbcClient.sql("DROP SCHEMA IF EXISTS " + schemaName + " CASCADE").update();
    }

    private void migrate(String schemaName, String location) {
        Flyway.configure()
                .dataSource(dataSource)
                .schemas(schemaName)
                .defaultSchema(schemaName)
                .createSchemas(true)
                .locations(location)
                .load()
                .migrate();
    }
}
