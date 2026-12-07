package de.kirchrath.andy.platform.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;

import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.platform.api.TenantContext;

class EventHandlerTenantInterceptorTest {

    public static class Handlers {

        final List<Optional<UUID>> contexts = new ArrayList<>();
        TenantContext context;

        @EventHandler(topics = "tenant_data")
        public void handle(TestEvent event) {
            contexts.add(context.current());
        }

        @EventHandler(topics = "tenants", global = true)
        public void handleGlobal(TestEvent event) {
            contexts.add(context.current());
        }

        public Optional<UUID> other() {
            return context.tenantId();
        }
    }

    private final TenantContext context = new TenantContext("andy");
    private final EventTenant eventTenant = new EventTenant();
    private final Handlers target = new Handlers();
    private final Handlers handlers = proxy();

    private Handlers proxy() {
        target.context = context;
        var factory = new ProxyFactory(target);
        factory.setProxyTargetClass(true);
        factory.addAdvice(new EventHandlerTenantInterceptor(context, eventTenant));
        return (Handlers) factory.getProxy();
    }

    @Test
    void thatAnEventOfATenantShouldResultIntoTheHandlerRunningInThatTenantAndNoContextAfterwards() {
        // given
        var tenantId = UUID.randomUUID();
        eventTenant.set(tenantId);

        // when
        handlers.handle(new TestEvent("one"));

        // then
        assertThat(target.contexts).containsExactly(Optional.of(tenantId));
        assertThat(context.tenantId()).isEmpty();
    }

    @Test
    void thatAnEventWithoutTenantShouldResultIntoAnErrorAndNoCallOfTheHandler() {
        // when / then
        assertThatThrownBy(() -> handlers.handle(new TestEvent("lost")))
                .isInstanceOf(MissingEventTenantException.class)
                .hasMessageContaining("handle");
        assertThat(target.contexts).isEmpty();
    }

    @Test
    void thatAGlobalHandlerShouldResultIntoTheGlobalContextWhateverTheEventCarries() {
        // given
        eventTenant.set(UUID.randomUUID());

        // when
        handlers.handleGlobal(new TestEvent("tenant"));

        // then
        assertThat(target.contexts).containsExactly(Optional.empty());
        assertThatThrownBy(context::current).isInstanceOf(de.kirchrath.andy.platform.api.NoTenantContextException.class);
    }

    @Test
    void thatAMethodWithoutEventHandlerShouldResultIntoACallWithoutContext() {
        // when / then
        assertThat(handlers.other()).isEmpty();
    }
}
