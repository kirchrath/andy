package de.kirchrath.andy.graph.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.Serializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.retrytopic.RetryTopicComponentFactory;
import org.springframework.kafka.retrytopic.RetryTopicConfiguration;
import org.springframework.kafka.retrytopic.RetryTopicConfigurationBuilder;
import org.springframework.kafka.retrytopic.RetryTopicConfigurationSupport;
import org.springframework.kafka.retrytopic.RetryTopicNamesProviderFactory;
import org.springframework.kafka.retrytopic.SuffixingRetryTopicNamesProviderFactory.SuffixingRetryTopicNamesProvider;
import org.springframework.kafka.support.serializer.DelegatingByTypeSerializer;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * Failed events of the element services and of andy-project are retried on a retry topic each with a fixed delay and then
 * go to the dead letter topic of andy-graph. Every consumed topic has its own retry topic, so that a retried event
 * always reaches the listener (and its event type) it came from. Topic names follow the Andy convention instead of
 * Spring's suffixes.
 */
@Configuration
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "server", matchIfMissing = true)
@EnableKafka
@EnableConfigurationProperties(RetryProperties.class)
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
                        return properties.isDltTopic() ? topicProperties.dlt() : retryTopicOf(topic);
                    }
                };
            }
        };
    }

    /** The retry topics need a scheduler for the delay between the attempts. */
    @Bean
    ThreadPoolTaskScheduler taskScheduler() {
        var scheduler = new ThreadPoolTaskScheduler();
        scheduler.setThreadNamePrefix("retry-");
        return scheduler;
    }

    /** Read when the topics are set up, not in the constructor of the base class, which runs before the fields are set. */
    private String retryTopicOf(String topic) {
        return Map.of(
                topicProperties.task(), topicProperties.taskRetry(),
                topicProperties.note(), topicProperties.noteRetry(),
                topicProperties.appointment(), topicProperties.appointmentRetry(),
                topicProperties.alert(), topicProperties.alertRetry(),
                topicProperties.invoice(), topicProperties.invoiceRetry(),
                topicProperties.contract(), topicProperties.contractRetry(),
                topicProperties.shoppingItem(), topicProperties.shoppingItemRetry(),
                topicProperties.project(), topicProperties.projectRetry()).get(topic);
    }

    @Bean
    RetryTopicConfiguration taskRetryTopic(ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.task(), producerFactory, retryProperties);
    }

    @Bean
    RetryTopicConfiguration noteRetryTopic(ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.note(), producerFactory, retryProperties);
    }

    @Bean
    RetryTopicConfiguration appointmentRetryTopic(
            ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.appointment(), producerFactory, retryProperties);
    }

    @Bean
    RetryTopicConfiguration alertRetryTopic(ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.alert(), producerFactory, retryProperties);
    }

    @Bean
    RetryTopicConfiguration invoiceRetryTopic(ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.invoice(), producerFactory, retryProperties);
    }

    @Bean
    RetryTopicConfiguration contractRetryTopic(ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.contract(), producerFactory, retryProperties);
    }

    @Bean
    RetryTopicConfiguration shoppingItemRetryTopic(
            ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.shoppingItem(), producerFactory, retryProperties);
    }

    @Bean
    RetryTopicConfiguration projectRetryTopic(ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.project(), producerFactory, retryProperties);
    }

    private RetryTopicConfiguration retryTopic(
            String topic, ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return RetryTopicConfigurationBuilder.newInstance()
                .maxAttempts(retryProperties.retries() + 1)
                .fixedBackOff(retryProperties.delay().toMillis())
                .useSingleTopicForSameIntervals()
                .includeTopic(topic)
                .create(retryKafkaTemplate(producerFactory));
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
