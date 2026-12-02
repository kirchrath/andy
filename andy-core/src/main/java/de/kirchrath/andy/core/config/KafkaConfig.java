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
                        if (properties.isDltTopic()) {
                            return topicProperties.dlt();
                        }
                        return retryTopicOf(topic);
                    }
                };
            }
        };
    }

    /**
     * One retry topic per topic: the retry listeners of the topics share the consumer group, so on a shared retry topic only one of
     * them would get the messages, and a failed event would come back to the handler of another kind.
     * Read when the topics are set up, not in the constructor of the base class, which runs before the fields are set.
     */
    private String retryTopicOf(String topic) {
        return Map.of(
                topicProperties.mailEmail(), topicProperties.mailEmailRetry(),
                topicProperties.project(), topicProperties.projectRetry(),
                topicProperties.taskChanges(), topicProperties.taskChangesRetry(),
                topicProperties.noteChanges(), topicProperties.noteChangesRetry(),
                topicProperties.appointmentChanges(), topicProperties.appointmentChangesRetry(),
                topicProperties.alertChanges(), topicProperties.alertChangesRetry()).get(topic);
    }

    @Bean
    RetryTopicConfiguration mailEmailRetryTopic(ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.mailEmail(), producerFactory, retryProperties);
    }

    @Bean
    RetryTopicConfiguration projectRetryTopic(ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.project(), producerFactory, retryProperties);
    }

    @Bean
    RetryTopicConfiguration taskChangesRetryTopic(
            ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.taskChanges(), producerFactory, retryProperties);
    }

    @Bean
    RetryTopicConfiguration noteChangesRetryTopic(
            ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.noteChanges(), producerFactory, retryProperties);
    }

    @Bean
    RetryTopicConfiguration appointmentChangesRetryTopic(
            ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.appointmentChanges(), producerFactory, retryProperties);
    }

    @Bean
    RetryTopicConfiguration alertChangesRetryTopic(
            ProducerFactory<?, ?> producerFactory, RetryProperties retryProperties) {
        return retryTopic(topicProperties.alertChanges(), producerFactory, retryProperties);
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
