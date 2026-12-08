package de.kirchrath.andy;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.UUIDSerializer;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;

/** Sends an event of a tenant to the event bus the way another instance would. */
public final class KafkaTestSender {

    private KafkaTestSender() {
    }

    public static void send(KafkaConnectionDetails connection, String topic, UUID key, String json, UUID tenantId) {
        var producer = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                Map.<String, Object>of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, String.join(",", connection.getBootstrapServers())),
                new UUIDSerializer(), new StringSerializer()));
        var record = new ProducerRecord<>(topic, key, json);
        record.headers().add("andy-tenant", tenantId.toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("andy-user", "user-sub".getBytes(StandardCharsets.UTF_8));
        producer.send(record).join();
        producer.destroy();
    }
}
