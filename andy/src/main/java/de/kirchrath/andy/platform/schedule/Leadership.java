package de.kirchrath.andy.platform.schedule;

import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import de.kirchrath.andy.platform.api.TenantContext;

/**
 * Of several running instances exactly one leads: the one whose database connection holds the lock. The lock ends with the
 * connection, so another instance takes over when this one stops, fails or loses the database.
 */
public class Leadership implements AutoCloseable {

    /** The key of the advisory lock in PostgreSQL, any number no other lock of the database uses. */
    static final long LOCK_KEY = 0x616e6479_4c454144L;

    private static final Logger LOG = LoggerFactory.getLogger(Leadership.class);
    private static final int VALIDATION_SECONDS = 2;

    private final DataSource dataSource;
    private final TenantContext context;
    private Connection held;

    public Leadership(DataSource dataSource, TenantContext context) {
        this.dataSource = dataSource;
        this.context = context;
    }

    /** Whether this instance leads; if no other one does, it takes the lead. */
    public synchronized boolean isHeld() {
        try {
            if (held != null) {
                if (held.isValid(VALIDATION_SECONDS)) {
                    return true;
                }
                LOG.warn("The lead over the schedules is lost with its database connection");
                discard();
            }
            return take();
        } catch (SQLException e) {
            LOG.warn("Whether this instance leads the schedules cannot be checked, they pause", e);
            return false;
        }
    }

    @Override
    public synchronized void close() throws SQLException {
        if (held != null) {
            try (var statement = held.createStatement()) {
                statement.execute("SELECT pg_advisory_unlock(" + LOCK_KEY + ")");
            } finally {
                release();
            }
        }
    }

    private boolean take() throws SQLException {
        Connection connection;
        try (var ignored = context.enterGlobal()) {
            connection = dataSource.getConnection();
        }
        if (lock(connection)) {
            held = connection;
            LOG.info("This instance leads the schedules");
            return true;
        }
        connection.close();
        return false;
    }

    private static boolean lock(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
                var result = statement.executeQuery("SELECT pg_try_advisory_lock(" + LOCK_KEY + ")")) {
            result.next();
            return result.getBoolean(1);
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
    }

    /** Ends the connection for good: back in the pool it could still hold the lock without anybody leading. */
    private void discard() {
        try (var connection = held) {
            held = null;
            connection.abort(Runnable::run);
        } catch (SQLException e) {
            LOG.debug("The lost connection was closed already", e);
        }
    }

    private void release() throws SQLException {
        var connection = held;
        held = null;
        connection.close();
    }
}
