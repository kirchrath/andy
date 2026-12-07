package de.kirchrath.andy.platform.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.core.annotation.AliasFor;
import org.springframework.kafka.annotation.BackOff;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.SameIntervalTopicReuseStrategy;

/**
 * Marks a method that handles the events of a topic; its parameter is the event. It runs in the context of the tenant of the
 * event. In the server edition it is a Kafka listener in the consumer group of its module ({@code andy-<module>}); a failing
 * event is retried on the retry topic of the handler and then goes to the dead letter topic of the service
 * ({@code app.kafka.topics.dlt}), both keep the tenant header; one reader logs the dead letters for the whole service
 * ({@code DeadLetterReader}). In the local edition the event bus of the process delivers to
 * it. Both editions retry {@code andy.events.retries} times after {@code andy.events.retry-delay}.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@KafkaListener
@RetryableTopic(
        attempts = "#{${andy.events.retries:10} + 1}",
        backOff = @BackOff(delayString = "#{T(org.springframework.boot.convert.DurationStyle)"
                + ".detectAndParse('${andy.events.retry-delay:10s}').toMillis()}"),
        dltTopicSuffix = "${app.kafka.topics.dlt}",
        autoStartDltHandler = "false",
        sameIntervalTopicReuseStrategy = SameIntervalTopicReuseStrategy.SINGLE_TOPIC)
public @interface EventHandler {

    /** The topics to listen to (property placeholders are resolved). */
    @AliasFor(annotation = KafkaListener.class, attribute = "topics")
    String[] topics();

    /**
     * The retry topic of this handler, {@code andy_<module>_<content>_retry} (property placeholders are resolved); only the
     * server edition uses it.
     */
    @AliasFor(annotation = RetryableTopic.class, attribute = "retryTopicSuffix")
    String retryTopic();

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
