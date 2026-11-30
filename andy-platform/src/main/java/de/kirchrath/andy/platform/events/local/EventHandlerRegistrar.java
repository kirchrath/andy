package de.kirchrath.andy.platform.events.local;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.env.Environment;

import de.kirchrath.andy.platform.events.EventHandler;

/** Finds the methods with {@code @EventHandler} of all beans (local edition; in the server edition Kafka does that). */
public class EventHandlerRegistrar implements BeanPostProcessor {

    private final Environment environment;
    private final List<LocalSubscription> subscriptions = new CopyOnWriteArrayList<>();

    public EventHandlerRegistrar(Environment environment) {
        this.environment = environment;
    }

    public List<LocalSubscription> subscriptions() {
        return List.copyOf(subscriptions);
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        var target = AopUtils.getTargetClass(bean);
        MethodIntrospector.selectMethods(target,
                (MethodIntrospector.MetadataLookup<EventHandler>) method ->
                        AnnotatedElementUtils.findMergedAnnotation(method, EventHandler.class))
                .forEach((method, handler) -> subscriptions.add(subscription(bean, beanName, method, handler)));
        return bean;
    }

    private LocalSubscription subscription(Object bean, String beanName, Method method, EventHandler handler) {
        var topics = List.of(handler.topics()).stream().map(environment::resolveRequiredPlaceholders).toList();
        var eventType = method.getParameterTypes()[0];
        var invocable = AopUtils.selectInvocableMethod(method, bean.getClass());
        var consumer = beanName + "#" + method.getName() + "(" + eventType.getSimpleName() + ")";
        return new LocalSubscription(consumer, topics, bean, invocable, eventType);
    }
}
