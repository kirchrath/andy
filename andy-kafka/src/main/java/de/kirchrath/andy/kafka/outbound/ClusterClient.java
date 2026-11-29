package de.kirchrath.andy.kafka.outbound;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.KafkaException;
import org.apache.kafka.common.header.Headers;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.kafka.config.SourceProperties;
import de.kirchrath.andy.kafka.exception.ClusterPollException;
import lombok.extern.slf4j.Slf4j;

/**
 * Reads the messages of the dead letter topics of foreign clusters. One consumer per cluster stays open between the
 * polls; it only reads (the cluster is not changed) and commits what was handled under the group {@code andy-kafka}.
 * Not thread safe: only the scheduler calls it.
 */
@Slf4j
@Component
public class ClusterClient {

    static final String GROUP_ID = "andy-kafka";
    private static final String DLT_ORIGINAL_TOPIC = "kafka_dlt-original-topic";
    private static final String DLT_EXCEPTION_CLASS = "kafka_dlt-exception-fqcn";
    private static final String DLT_EXCEPTION_MESSAGE = "kafka_dlt-exception-message";
    /** New topics that match the pattern are found after at most this long. */
    private static final String METADATA_MAX_AGE_MS = "30000";

    private final ConsumerFactory consumerFactory;
    private final SourceProperties sourceProperties;
    private final Map<String, Consumer<byte[], byte[]>> consumers = new HashMap<>();

    public ClusterClient(ConsumerFactory consumerFactory, SourceProperties sourceProperties) {
        this.consumerFactory = consumerFactory;
        this.sourceProperties = sourceProperties;
    }

    /** The messages that arrived since the last commit (new groups start at the end of each topic). */
    public List<PolledMessage> poll(String name, SourceProperties.Cluster cluster) {
        try {
            var consumer = consumers.computeIfAbsent(name, key -> open(cluster));
            var messages = new ArrayList<PolledMessage>();
            for (var record : consumer.poll(sourceProperties.pollTimeout())) {
                messages.add(toMessage(record));
            }
            return List.copyOf(messages);
        } catch (KafkaException exception) {
            close(name);
            throw new ClusterPollException("Cannot read cluster " + name, exception);
        }
    }

    /** Remembers that everything polled so far was handled. */
    public void commit(String name) {
        try {
            var consumer = consumers.get(name);
            if (consumer != null) {
                consumer.commitSync();
            }
        } catch (KafkaException exception) {
            close(name);
            throw new ClusterPollException("Cannot commit for cluster " + name, exception);
        }
    }

    /** Closes the consumer; the next poll opens a new one that continues after the last commit. */
    public void close(String name) {
        var consumer = consumers.remove(name);
        if (consumer != null) {
            try {
                consumer.close(Duration.ZERO);
            } catch (KafkaException exception) {
                log.debug("Closing the consumer of cluster {} failed", name, exception);
            }
        }
    }

    private Consumer<byte[], byte[]> open(SourceProperties.Cluster cluster) {
        var properties = new HashMap<String, Object>();
        properties.put(ConsumerConfig.METADATA_MAX_AGE_CONFIG, METADATA_MAX_AGE_MS);
        properties.putAll(cluster.properties());
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, cluster.bootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, GROUP_ID);
        properties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class);
        var consumer = consumerFactory.create(properties);
        consumer.subscribe(Pattern.compile(cluster.topicPattern()));
        return consumer;
    }

    private PolledMessage toMessage(ConsumerRecord<byte[], byte[]> record) {
        var headers = record.headers();
        return new PolledMessage(
                record.topic(),
                record.partition(),
                record.offset(),
                Instant.ofEpochMilli(record.timestamp()),
                text(record.key()),
                text(record.value()),
                header(headers, DLT_ORIGINAL_TOPIC),
                header(headers, DLT_EXCEPTION_CLASS),
                header(headers, DLT_EXCEPTION_MESSAGE));
    }

    private String header(Headers headers, String name) {
        var header = headers.lastHeader(name);
        return header == null ? null : text(header.value());
    }

    private String text(byte[] bytes) {
        return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
    }
}
