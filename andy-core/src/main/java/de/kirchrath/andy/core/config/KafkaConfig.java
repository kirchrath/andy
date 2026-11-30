package de.kirchrath.andy.core.config;

import java.util.LinkedHashMap;
import java.util.List;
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

/**
 * Failed emails of andy-mail, projects of andy-project and elements of the element services are retried on a retry topic each with a fixed delay and then
 * go to the dead letter topic of andy-core. Topic names follow the Andy convention instead of Spring's suffixes.
 */
@Configuration
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "server", matchIfMissing = true)
@EnableKafka
@EnableConfigurationProperties({TopicProperties.class, RetryProperties.class})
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
                        if (properties.isDltTopic()) {
                            return topicProperties.dlt();
                        }
                        if (topic.equals(topicProperties.project())) {
                            return topicProperties.projectRetry();
                        }
                        return topic.equals(topicProperties.mailEmail())
                                ? topicProperties.mailEmailRetry()
                                : topicProperties.elementRetry();
                    }
                };
            }
        };
    }

    @Bean
    RetryTopicConfiguration mailEmailRetryTopic(ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return RetryTopicConfigurationBuilder.newInstance()
                .maxAttempts(retryProperties.retries() + 1)
                .fixedBackOff(retryProperties.delay().toMillis())
                .useSingleTopicForSameIntervals()
                .includeTopic(topicProperties.mailEmail())
                .create(retryKafkaTemplate(producerFactory));
    }

    @Bean
    RetryTopicConfiguration projectRetryTopic(ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return RetryTopicConfigurationBuilder.newInstance()
                .maxAttempts(retryProperties.retries() + 1)
                .fixedBackOff(retryProperties.delay().toMillis())
                .useSingleTopicForSameIntervals()
                .includeTopic(topicProperties.project())
                .create(retryKafkaTemplate(producerFactory));
    }

    @Bean
    RetryTopicConfiguration elementRetryTopic(ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return RetryTopicConfigurationBuilder.newInstance()
                .maxAttempts(retryProperties.retries() + 1)
                .fixedBackOff(retryProperties.delay().toMillis())
                .useSingleTopicForSameIntervals()
                .includeTopics(List.of(
                        topicProperties.taskChanges(),
                        topicProperties.noteChanges(),
                        topicProperties.appointmentChanges(),
                        topicProperties.alertChanges()))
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
