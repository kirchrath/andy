package de.kirchrath.andy.kafka.outbound;

import java.util.Map;

import org.apache.kafka.clients.consumer.Consumer;

/** Creates the consumer of a foreign cluster from its client properties; replaceable in tests. */
@FunctionalInterface
public interface ConsumerFactory {

    Consumer<byte[], byte[]> create(Map<String, Object> properties);
}
