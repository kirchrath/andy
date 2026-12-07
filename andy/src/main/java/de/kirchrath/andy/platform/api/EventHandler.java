package de.kirchrath.andy.platform.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.core.annotation.AliasFor;
import org.springframework.kafka.annotation.KafkaListener;

/**
 * Marks a method that handles the events of a topic; its parameter is the event. It runs in the context of the tenant of the
 * event. In the server edition it is a Kafka
 * listener (the retry and dead letter topics are set up per service, see {@code KafkaConfig}), in the local edition the event
 * bus of the process delivers to it.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@KafkaListener
public @interface EventHandler {

    /** The topics to listen to (property placeholders are resolved). */
    @AliasFor(annotation = KafkaListener.class, attribute = "topics")
    String[] topics();

    /**
     * Consumer properties of this listener, e.g. the Java type of the events ({@code spring.json.value.default.type=...});
     * only the server edition uses them, the local edition takes the type of the parameter.
     */
    @AliasFor(annotation = KafkaListener.class, attribute = "properties")
    String[] properties() default {};

    /**
     * Whether the events have no tenant (e.g. the tenants themselves): the handler then runs in the global context. Only the
     * tenant register and the platform have such handlers; every other handler runs in the tenant of the event (header
     * {@code andy-tenant}), an event without it is an error.
     */
    boolean global() default false;
}
