package de.kirchrath.andy.platform.api;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Lets only one of the running instances at a time do a piece of work of a tenant. */
@Component
public class TransactionLock {

    private final JdbcClient jdbcClient;

    public TransactionLock(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Waits until no other transaction of this tenant holds the lock and keeps it until the end of the own transaction. */
    public void acquire(String name) {
        jdbcClient.sql("SELECT pg_advisory_xact_lock(hashtextextended(current_schema() || '/' || ?, 0))")
                .param(name)
                .query((result, row) -> name)
                .single();
    }
}
