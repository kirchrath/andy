package de.kirchrath.andy.platform.events;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.UUID;

import org.aopalliance.intercept.MethodInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.core.Ordered;

import de.kirchrath.andy.platform.api.ActiveTenants;
import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.platform.api.TenantContext;

class EventHandlerTenantPostProcessorTest {

    public static class Handler {

        TenantContext context;

        @EventHandler(topics = "tenant_data", retryTopic = "andy_platform_tenant_data_retry")
        public Optional<UUID> handle(TestEvent event) {
            return context.current();
        }
    }

    public static class NoHandler {
    }

    private final TenantContext context = new TenantContext("andy");
    private final EventTenant eventTenant = new EventTenant();
    private final EventHandlerTenantPostProcessor postProcessor = postProcessor();

    private EventHandlerTenantPostProcessor postProcessor() {
        var beans = new StaticListableBeanFactory();
        beans.addBean("interceptor", new EventHandlerTenantInterceptor(context, eventTenant, new StaticListableBeanFactory().getBeanProvider(ActiveTenants.class)));
        return new EventHandlerTenantPostProcessor(beans.getBeanProvider(EventHandlerTenantInterceptor.class));
    }

    private Handler handler() {
        var handler = new Handler();
        handler.context = context;
        return handler;
    }

    @Test
    void thatABeanWithEventHandlersShouldResultIntoAProxyRunningThemInTheTenantOfTheEvent() {
        // given
        var tenantId = UUID.randomUUID();
        eventTenant.set(tenantId);

        // when
        var bean = (Handler) postProcessor.postProcessAfterInitialization(handler(), "handler");

        // then
        assertThat(AopUtils.isCglibProxy(bean)).isTrue();
        assertThat(bean.handle(new TestEvent("one"))).contains(tenantId);
    }

    @Test
    void thatABeanThatIsAlreadyAProxyShouldResultIntoTheSameProxyWithTheInterceptorFirst() {
        // given
        eventTenant.set(UUID.randomUUID());
        var factory = new ProxyFactory(handler());
        factory.setProxyTargetClass(true);
        factory.addAdvice((MethodInterceptor) invocation -> invocation.proceed());
        var proxy = factory.getProxy();

        // when
        var bean = postProcessor.postProcessAfterInitialization(proxy, "handler");

        // then
        assertThat(bean).isSameAs(proxy);
        assertThat(((Advised) bean).getAdvisors()[0].getAdvice()).isInstanceOf(EventHandlerTenantInterceptor.class);
        assertThat(((Handler) bean).handle(new TestEvent("one"))).isPresent();
    }

    @Test
    void thatABeanWithoutEventHandlersShouldResultIntoTheBeanItself() {
        // given
        var bean = new NoHandler();

        // when / then
        assertThat(postProcessor.postProcessAfterInitialization(bean, "noHandler")).isSameAs(bean);
    }

    @Test
    void thatThePostProcessorShouldRunBeforeTheOnesThatRegisterTheHandlers() {
        assertThat(postProcessor.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
    }
}
