package de.kirchrath.andy.platform.events.local;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

import de.kirchrath.andy.platform.api.TenantContext;

/**
 * The log of the local event bus in the database: every published event is a row, every handler remembers the position up to
 * which it has handled the events, and events that a handler could not handle end up in the dead letters. The tables live in
 * an own schema, so they do not depend on the schema of any service.
 */
public class LocalEventLog {

    static final String SCHEMA = "andy_events";
    private static final int ERROR_LENGTH = 2000;

    private final JdbcClient jdbc;
    private final TransactionOperations ownTransaction;
    private final TenantContext context;

    public LocalEventLog(JdbcClient jdbc, PlatformTransactionManager transactionManager, TenantContext context) {
        this.jdbc = jdbc;
        this.context = context;
        // The services publish after the commit of their change: the row is written in a transaction of its own.
        var template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.ownTransaction = template;
    }

    /** Creates the tables if they do not exist yet. */
    public void createTables() {
        context.runGlobal(() -> {
            jdbc.sql("CREATE SCHEMA IF NOT EXISTS " + SCHEMA).update();
            jdbc.sql("""
                    CREATE TABLE IF NOT EXISTS %s.event_log (
                        id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                        topic TEXT NOT NULL,
                        event_key UUID NOT NULL,
                        payload TEXT NOT NULL,
                        created_date TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now())""".formatted(SCHEMA)).update();
            jdbc.sql("ALTER TABLE %s.event_log ADD COLUMN IF NOT EXISTS tenant_id UUID".formatted(SCHEMA)).update();
            jdbc.sql("ALTER TABLE %s.event_log ADD COLUMN IF NOT EXISTS user_id TEXT".formatted(SCHEMA)).update();
            jdbc.sql("CREATE INDEX IF NOT EXISTS event_log_topic_idx ON %s.event_log (topic, id)".formatted(SCHEMA)).update();
            jdbc.sql("""
                    CREATE TABLE IF NOT EXISTS %s.event_offset (
                        consumer TEXT PRIMARY KEY,
                        last_id BIGINT NOT NULL)""".formatted(SCHEMA)).update();
            jdbc.sql("""
                    CREATE TABLE IF NOT EXISTS %s.event_dead_letter (
                        id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                        consumer TEXT NOT NULL,
                        event_id BIGINT NOT NULL,
                        topic TEXT NOT NULL,
                        event_key UUID NOT NULL,
                        payload TEXT NOT NULL,
                        error TEXT NOT NULL,
                        created_date TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now())""".formatted(SCHEMA)).update();
        });
    }

    /** Appends an event of the tenant (none for a global event) and its user (none without) and returns its position. */
    public long append(String topic, UUID key, UUID tenantId, String userId, String payload) {
        return context.callGlobal(() -> Objects.requireNonNull(ownTransaction.execute(status -> jdbc
                    .sql("""
                            INSERT INTO %s.event_log (topic, event_key, tenant_id, user_id, payload)
                            VALUES (:topic, :key, :tenantId, :userId, :payload) RETURNING id""".formatted(SCHEMA))
                    .param("topic", topic)
                    .param("key", key)
                    .param("tenantId", tenantId)
                    .param("userId", userId)
                    .param("payload", payload)
                    .query(Long.class)
                    .single())));
    }

    /** The events of the topics after the position, in the order they were published. */
    public List<LoggedEvent> next(Collection<String> topics, long afterId, int limit) {
        return context.callGlobal(() -> jdbc.sql("""
                    SELECT id, topic, event_key, tenant_id, user_id, payload FROM %s.event_log
                    WHERE topic IN (:topics) AND id > :after ORDER BY id LIMIT :limit""".formatted(SCHEMA))
                    .param("topics", topics)
                    .param("after", afterId)
                    .param("limit", limit)
                    .query((rs, row) -> new LoggedEvent(
                            rs.getLong("id"),
                            rs.getString("topic"),
                            rs.getObject("event_key", UUID.class),
                            rs.getObject("tenant_id", UUID.class),
                            rs.getString("user_id"),
                            rs.getString("payload")))
                    .list());
    }

    /** The position up to which the handler has handled the events; 0 for a new handler, which then reads all events. */
    public long offset(String consumer) {
        return context.callGlobal(() -> jdbc.sql("SELECT last_id FROM %s.event_offset WHERE consumer = :consumer".formatted(SCHEMA))
                    .param("consumer", consumer)
                    .query(Long.class)
                    .optional()
                    .orElse(0L));
    }

    public void saveOffset(String consumer, long lastId) {
        context.runGlobal(() -> {
            jdbc.sql("""
                    INSERT INTO %s.event_offset (consumer, last_id) VALUES (:consumer, :last)
                    ON CONFLICT (consumer) DO UPDATE SET last_id = EXCLUDED.last_id""".formatted(SCHEMA))
                    .param("consumer", consumer)
                    .param("last", lastId)
                    .update();
        });
    }

    /** Keeps an event that the handler could not handle for the operator. */
    public void deadLetter(String consumer, LoggedEvent event, String error) {
        context.runGlobal(() -> {
            jdbc.sql("""
                    INSERT INTO %s.event_dead_letter (consumer, event_id, topic, event_key, payload, error)
                    VALUES (:consumer, :eventId, :topic, :key, :payload, :error)""".formatted(SCHEMA))
                    .param("consumer", consumer)
                    .param("eventId", event.id())
                    .param("topic", event.topic())
                    .param("key", event.key())
                    .param("payload", event.payload())
                    .param("error", error.length() > ERROR_LENGTH ? error.substring(0, ERROR_LENGTH) : error)
                    .update();
        });
    }

    public long deadLetterCount() {
        return context.callGlobal(() -> jdbc.sql("SELECT count(*) FROM %s.event_dead_letter".formatted(SCHEMA)).query(Long.class).single());
    }
}
