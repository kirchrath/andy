package de.kirchrath.andy.kafka.outbound;

import java.time.Instant;

/** A message of a foreign dead letter topic; {@code exception*} and {@code originalTopic} come from Spring's DLT headers. */
public record PolledMessage(
        String topic,
        int partition,
        long offset,
        Instant timestamp,
        String key,
        String value,
        String originalTopic,
        String exceptionClass,
        String exceptionMessage) {
}
