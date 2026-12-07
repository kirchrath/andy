package de.kirchrath.andy.platform.events;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.core.annotation.AnnotatedElementUtils;

import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.platform.api.TenantContext;

/**
 * Runs every method with {@code @EventHandler} in the context of the tenant of its event, or in the global context if the
 * handler is global; an event without tenant for a handler of tenant data is an error.
 */
public class EventHandlerTenantInterceptor implements MethodInterceptor {

    private final TenantContext context;
    private final EventTenant eventTenant;

    public EventHandlerTenantInterceptor(TenantContext context, EventTenant eventTenant) {
        this.context = context;
        this.eventTenant = eventTenant;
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
        try (var ignored = context.enterTenant(tenantId)) {
            return invocation.proceed();
        }
    }
}
