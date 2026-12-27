package de.kirchrath.andy.platform.schedule;

import org.aopalliance.intercept.MethodInterceptor;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Lets the {@code @Scheduled} methods of all beans run in the leading instance only; in the others they do nothing. It runs
 * before the post processor that registers the schedules, so they are called through it.
 */
public class LeaderSchedulePostProcessor implements BeanPostProcessor, Ordered {

    private final ObjectProvider<Leadership> leadership;

    public LeaderSchedulePostProcessor(ObjectProvider<Leadership> leadership) {
        this.leadership = leadership;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        var schedules = MethodIntrospector.selectMethods(AopUtils.getTargetClass(bean),
                (MethodIntrospector.MetadataLookup<Scheduled>) method ->
                        AnnotatedElementUtils.findMergedAnnotation(method, Scheduled.class)).keySet();
        if (schedules.isEmpty()) {
            return bean;
        }
        var factory = new ProxyFactory(bean);
        factory.setProxyTargetClass(true);
        factory.addAdvice((MethodInterceptor) invocation ->
                !schedules.contains(invocation.getMethod()) || leadership.getObject().isHeld() ? invocation.proceed() : null);
        return factory.getProxy();
    }
}
