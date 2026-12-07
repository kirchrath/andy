package de.kirchrath.andy.platform.events;

import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.Serializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.retrytopic.RetryTopicBeanNames;
import org.springframework.kafka.retrytopic.RetryTopicComponentFactory;
import org.springframework.kafka.retrytopic.RetryTopicConfigurationSupport;
import org.springframework.kafka.retrytopic.RetryTopicNamesProviderFactory;
import org.springframework.kafka.retrytopic.RetryTopicSchedulerWrapper;
import org.springframework.kafka.retrytopic.SuffixingRetryTopicNamesProviderFactory.SuffixingRetryTopicNamesProvider;
import org.springframework.kafka.support.serializer.DelegatingByTypeSerializer;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * Server edition: the retry and dead letter topics of the handlers carry the full names of the Andy convention instead of
 * Spring's suffixes ({@code @EventHandler} gives them as suffixes); see {@link de.kirchrath.andy.platform.api.EventHandler}.
 * Imported by {@link EventBusAutoConfiguration} only; no {@code @Configuration}, so the component scan does not find it.
 */
public class RetryTopics extends RetryTopicConfigurationSupport {

    @Override
    protected RetryTopicComponentFactory createComponentFactory() {
        return new RetryTopicComponentFactory() {
            @Override
            public RetryTopicNamesProviderFactory retryTopicNamesProviderFactory() {
                return properties -> new SuffixingRetryTopicNamesProvider(properties) {
                    @Override
                    public String getTopicName(String topic) {
                        return properties.isMainEndpoint() ? topic : properties.suffix();
                    }
                };
            }
        };
    }

    /** Schedules the delayed consumption of the retry topics; an own one, so it does not depend on @EnableScheduling. */
    @Bean(RetryTopicBeanNames.DEFAULT_SCHEDULER_WRAPPER_BEAN_NAME)
    RetryTopicSchedulerWrapper retryTopicScheduler() {
        var scheduler = new ThreadPoolTaskScheduler();
        scheduler.setThreadNamePrefix("retry-topics-");
        scheduler.initialize();
        return new RetryTopicSchedulerWrapper(scheduler);
    }

    /** Events that could not even be deserialized are forwarded as raw bytes, all others as JSON. */
    @Bean(RetryTopicBeanNames.DEFAULT_KAFKA_TEMPLATE_BEAN_NAME)
    KafkaTemplate<Object, Object> retryTopicKafkaTemplate(ProducerFactory<?, ?> producerFactory) {
        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                producerFactory.getConfigurationProperties(),
                rawOr(new UUIDSerializer()),
                rawOr(new JacksonJsonSerializer<>())));
    }

    private Serializer<Object> rawOr(Serializer<?> serializer) {
        Map<Class<?>, Serializer<?>> delegates = new LinkedHashMap<>();
        delegates.put(byte[].class, new ByteArraySerializer());
        delegates.put(Object.class, serializer);
        return new DelegatingByTypeSerializer(delegates, true);
    }
}
