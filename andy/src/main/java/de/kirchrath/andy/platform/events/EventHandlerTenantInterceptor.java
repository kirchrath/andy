package de.kirchrath.andy.platform.events;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;

import de.kirchrath.andy.platform.api.ActiveTenants;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.platform.api.TenantAvailability;
import de.kirchrath.andy.platform.api.TenantContext;

/**
 * Runs every method with {@code @EventHandler} in the context of the tenant of its event, or in the global context if the
 * handler is global. An event without tenant for a handler of tenant data is an error, so is an event of a locked tenant
 * (both are retried and kept as dead letter); an event of an unknown (e.g. deleted) tenant is dropped with a warning.
 * Without a tenant register (only the platform alone, e.g. in its tests) the tenant is not checked.
 */
public class EventHandlerTenantInterceptor implements MethodInterceptor {

    private static final Logger LOG = LoggerFactory.getLogger(EventHandlerTenantInterceptor.class);

    private final TenantContext context;
    private final EventTenant eventTenant;
    private final ObjectProvider<ActiveTenants> activeTenants;

    public EventHandlerTenantInterceptor(
            TenantContext context, EventTenant eventTenant, ObjectProvider<ActiveTenants> activeTenants) {
        this.context = context;
        this.eventTenant = eventTenant;
        this.activeTenants = activeTenants;
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        var handler = AnnotatedElementUtils.findMergedAnnotation(invocation.getMethod(), EventHandler.class);
        if (handler == null) {
            return invocation.proceed();
        }
        if (handler.global()) {
            try (var ignored = context.enterGlobal()) {
                return invocation.proceed();
            }
        }
        var tenantId = eventTenant.current()
                .orElseThrow(() -> new MissingEventTenantException(invocation.getMethod().toGenericString()));
        var register = activeTenants.getIfAvailable();
        var availability = register == null ? TenantAvailability.ACTIVE : register.availability(tenantId);
        if (availability == TenantAvailability.LOCKED) {
            throw new TenantLockedException(tenantId);
        }
        if (availability == TenantAvailability.UNKNOWN) {
            LOG.warn("Dropped an event for {} of the unknown tenant {}", invocation.getMethod().getName(), tenantId);
            return null;
        }
        try (var ignored = context.enterTenant(tenantId)) {
            return invocation.proceed();
        }
    }
}
