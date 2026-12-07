package de.kirchrath.andy.platform.events;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

import org.springframework.kafka.annotation.KafkaListenerAnnotationBeanPostProcessor.AnnotationEnhancer;

/**
 * Server edition: puts every handler without an own group into the consumer group of its module ({@code andy-<module>}, the
 * package below {@code de.kirchrath.andy}), so modules that listen to the same topic each get all events.
 */
public class ModuleConsumerGroups implements AnnotationEnhancer {

    private static final String GROUP_ID = "groupId";

    private final String rootPackage;

    public ModuleConsumerGroups(String rootPackage) {
        this.rootPackage = rootPackage;
    }

    @Override
    public Map<String, Object> apply(Map<String, Object> attributes, AnnotatedElement element) {
        if (!(element instanceof Method method) || !"".equals(attributes.getOrDefault(GROUP_ID, ""))) {
            return attributes;
        }
        var packageName = method.getDeclaringClass().getPackageName();
        if (!packageName.startsWith(rootPackage + ".")) {
            return attributes;
        }
        var module = packageName.substring(rootPackage.length() + 1).split("\\.")[0];
        var enhanced = new HashMap<>(attributes);
        enhanced.put(GROUP_ID, "andy-" + module);
        return enhanced;
    }
}
