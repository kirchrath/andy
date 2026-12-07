package de.kirchrath.andy.admin.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.Serializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.retrytopic.RetryTopicBeanNames;
import org.springframework.kafka.retrytopic.RetryTopicComponentFactory;
import org.springframework.kafka.retrytopic.RetryTopicConfiguration;
import org.springframework.kafka.retrytopic.RetryTopicConfigurationBuilder;
import org.springframework.kafka.retrytopic.RetryTopicConfigurationSupport;
import org.springframework.kafka.retrytopic.RetryTopicNamesProviderFactory;
import org.springframework.kafka.retrytopic.RetryTopicSchedulerWrapper;
import org.springframework.kafka.retrytopic.SuffixingRetryTopicNamesProviderFactory.SuffixingRetryTopicNamesProvider;
import org.springframework.kafka.support.serializer.DelegatingByTypeSerializer;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * Failed status events of andy are retried on a retry topic with a fixed delay and then go to the dead letter topic of
 * andy-admin. Topic names follow the Andy convention instead of Spring's suffixes.
 */
@Configuration
@EnableKafka
@EnableConfigurationProperties({TopicProperties.class, RetryProperties.class, HeaderProperties.class})
public class KafkaConfig extends RetryTopicConfigurationSupport {

    private final TopicProperties topicProperties;

    public KafkaConfig(TopicProperties topicProperties) {
        this.topicProperties = topicProperties;
    }

    @Override
    protected RetryTopicComponentFactory createComponentFactory() {
        return new RetryTopicComponentFactory() {
            @Override
            public RetryTopicNamesProviderFactory retryTopicNamesProviderFactory() {
                return properties -> new SuffixingRetryTopicNamesProvider(properties) {
                    @Override
                    public String getTopicName(String topic) {
                        if (properties.isMainEndpoint()) {
                            return topic;
                        }
                        return properties.isDltTopic() ? topicProperties.dlt() : topicProperties.tenantStatusRetry();
                    }
                };
            }
        };
    }

    @Bean
    RetryTopicConfiguration tenantStatusRetryTopic(ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return RetryTopicConfigurationBuilder.newInstance()
                .maxAttempts(retryProperties.retries() + 1)
                .fixedBackOff(retryProperties.delay().toMillis())
                .useSingleTopicForSameIntervals()
                .includeTopic(topicProperties.tenantStatus())
                .create(retryKafkaTemplate(producerFactory));
    }

    /** Schedules the delayed consumption of the retry topic; andy-admin has no other task scheduler. */
    @Bean(RetryTopicBeanNames.DEFAULT_SCHEDULER_WRAPPER_BEAN_NAME)
    RetryTopicSchedulerWrapper retryTopicScheduler() {
        var scheduler = new ThreadPoolTaskScheduler();
        scheduler.setThreadNamePrefix("retry-topics-");
        scheduler.initialize();
        return new RetryTopicSchedulerWrapper(scheduler);
    }

    /** Events that could not even be deserialized are forwarded as raw bytes, all others as JSON. */
    private KafkaTemplate<Object, Object> retryKafkaTemplate(ProducerFactory<?, ?> producerFactory) {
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
