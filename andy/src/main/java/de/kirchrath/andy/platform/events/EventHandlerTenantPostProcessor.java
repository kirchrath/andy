package de.kirchrath.andy.platform.events;

import org.springframework.aop.framework.Advised;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotatedElementUtils;

import de.kirchrath.andy.platform.api.EventHandler;

/**
 * Puts {@link EventHandlerTenantInterceptor} in front of every bean with {@code @EventHandler} methods. It runs before the
 * post processors that register the handlers (Kafka, local event bus), so they call the handlers through it.
 */
public class EventHandlerTenantPostProcessor implements BeanPostProcessor, Ordered {

    private final ObjectProvider<EventHandlerTenantInterceptor> interceptor;

    public EventHandlerTenantPostProcessor(ObjectProvider<EventHandlerTenantInterceptor> interceptor) {
        this.interceptor = interceptor;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        var handlers = MethodIntrospector.selectMethods(AopUtils.getTargetClass(bean),
                (MethodIntrospector.MetadataLookup<EventHandler>) method ->
                        AnnotatedElementUtils.findMergedAnnotation(method, EventHandler.class));
        if (handlers.isEmpty()) {
            return bean;
        }
        if (bean instanceof Advised advised) {
            advised.addAdvice(0, interceptor.getObject());
            return bean;
        }
        var factory = new ProxyFactory(bean);
        factory.setProxyTargetClass(true);
        factory.addAdvice(interceptor.getObject());
        return factory.getProxy();
    }
}
