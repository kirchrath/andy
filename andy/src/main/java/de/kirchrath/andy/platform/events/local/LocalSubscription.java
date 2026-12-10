package de.kirchrath.andy.platform.events.local;

import java.lang.reflect.Method;
import java.util.List;

/**
 * A method with {@code @EventHandler}: the consumer name (it stays the same between starts, the position in the log belongs
 * to it), the topics, the bean, the method and the type of the event it takes.
 */
public record LocalSubscription(String consumer, List<String> topics, Object bean, Method method, Class<?> eventType) {
}
