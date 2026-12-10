package de.kirchrath.andy.platform.api;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The tenant the current thread works for; it decides the schema of every database connection. Without a context there is
 * no database access ({@link NoTenantContextException}). The global context (schema of the tenant register) is only for the
 * tenant register and the event bus of the platform.
 */
public class TenantContext {

    private static final String SCHEMA_PREFIX = "t_";

    private final ThreadLocal<Scope> scope = new ThreadLocal<>();
    private final String globalSchema;

    public TenantContext(String globalSchema) {
        this.globalSchema = globalSchema;
    }

    /** Works for the tenant until the returned scope is closed; the previous context is restored then. */
    public Entered enterTenant(UUID tenantId) {
        return enter(new Scope(tenantId));
    }

    /** Works in the global schema until the returned scope is closed (tenant register and platform only). */
    public Entered enterGlobal() {
        return enter(new Scope(null));
    }

    public <T> T callInTenant(UUID tenantId, Supplier<T> action) {
        try (var ignored = enterTenant(tenantId)) {
            return action.get();
        }
    }

    public void runInTenant(UUID tenantId, Runnable action) {
        try (var ignored = enterTenant(tenantId)) {
            action.run();
        }
    }

    public <T> T callGlobal(Supplier<T> action) {
        try (var ignored = enterGlobal()) {
            return action.get();
        }
    }

    public void runGlobal(Runnable action) {
        try (var ignored = enterGlobal()) {
            action.run();
        }
    }

    /** The tenant of the current thread; empty without a context and in the global context. */
    public Optional<UUID> tenantId() {
        return Optional.ofNullable(scope.get()).map(Scope::tenantId);
    }

    /** The tenant of the current context, empty in the global context; without a context it is an error. */
    public Optional<UUID> current() {
        var current = scope.get();
        if (current == null) {
            throw new NoTenantContextException();
        }
        return Optional.ofNullable(current.tenantId());
    }

    /** The schema of the current context. */
    public String schema() {
        return current().map(this::schemaOf).orElse(globalSchema);
    }

    /** The schema of a tenant: {@code t_} and its id without hyphens. */
    public String schemaOf(UUID tenantId) {
        return SCHEMA_PREFIX + tenantId.toString().replace("-", "");
    }

    public String globalSchema() {
        return globalSchema;
    }

    private Entered enter(Scope next) {
        var previous = scope.get();
        scope.set(next);
        return () -> {
            if (previous == null) {
                scope.remove();
            } else {
                scope.set(previous);
            }
        };
    }

    /** An entered context; closing it restores the previous one. */
    public interface Entered extends AutoCloseable {

        @Override
        void close();
    }

    private record Scope(UUID tenantId) {
    }
}
