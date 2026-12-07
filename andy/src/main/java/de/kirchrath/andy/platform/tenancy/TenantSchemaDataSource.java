package de.kirchrath.andy.platform.tenancy;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import org.springframework.jdbc.datasource.DelegatingDataSource;

import de.kirchrath.andy.platform.api.TenantContext;

/** Sets the schema of the current tenant context on every connection; without a context there is no connection. */
public class TenantSchemaDataSource extends DelegatingDataSource {

    private static final Pattern SCHEMA = Pattern.compile("[a-z0-9_]+");

    private final TenantContext context;

    public TenantSchemaDataSource(DataSource target, TenantContext context) {
        super(target);
        this.context = context;
    }

    @Override
    public Connection getConnection() throws SQLException {
        var schema = schema();
        return withSchema(super.getConnection(), schema);
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        var schema = schema();
        return withSchema(super.getConnection(username, password), schema);
    }

    private String schema() {
        var schema = context.schema();
        if (!SCHEMA.matcher(schema).matches()) {
            throw new IllegalStateException("Invalid schema name " + schema);
        }
        return schema;
    }

    private Connection withSchema(Connection connection, String schema) throws SQLException {
        // The name is checked above, so it cannot carry SQL; SET does not take bind parameters.
        try (var statement = connection.createStatement()) {
            statement.execute("SET search_path TO " + schema);
            return connection;
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
    }
}
