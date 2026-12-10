package de.kirchrath.andy.platform.events;

import java.nio.charset.StandardCharsets;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Headers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;

/**
 * Server edition: the one reader of the dead letter topic of the service. It logs each dead letter once, with the topic it
 * came from, the error and the tenant; the events stay in the topic for the operator. The handlers start no readers of
 * their own.
 */
public class DeadLetterReader {

    private static final Logger LOG = LoggerFactory.getLogger(DeadLetterReader.class);
    private static final String NONE = "-";

    private final String tenantHeader;

    public DeadLetterReader(String tenantHeader) {
        this.tenantHeader = tenantHeader;
    }

    @KafkaListener(
            id = "andy-dead-letters",
            topics = "${app.kafka.topics.dlt}",
            groupId = "andy-dead-letters",
            properties = {
                "key.deserializer=org.apache.kafka.common.serialization.ByteArrayDeserializer",
                "value.deserializer=org.apache.kafka.common.serialization.ByteArrayDeserializer"
            })
    public void read(ConsumerRecord<byte[], byte[]> record) {
        var headers = record.headers();
        LOG.error("Dead letter from {} for tenant {}: {}",
                header(headers, KafkaHeaders.DLT_ORIGINAL_TOPIC),
                header(headers, tenantHeader),
                header(headers, KafkaHeaders.DLT_EXCEPTION_MESSAGE));
    }

    private String header(Headers headers, String name) {
        var header = headers.lastHeader(name);
        return header == null ? NONE : new String(header.value(), StandardCharsets.UTF_8);
    }
}
