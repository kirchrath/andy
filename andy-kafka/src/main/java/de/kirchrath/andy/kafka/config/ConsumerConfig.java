package de.kirchrath.andy.kafka.config;

import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import de.kirchrath.andy.kafka.outbound.ConsumerFactory;

@Configuration
public class ConsumerConfig {

    /** The consumers of the foreign clusters are plain Kafka consumers. */
    @Bean
    ConsumerFactory consumerFactory() {
        return KafkaConsumer::new;
    }
}
