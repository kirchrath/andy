package de.kirchrath.andy.platform.events;

import java.util.UUID;

/**
 * Publishes an event of a service on a topic; the key of the message is the id of the element. The server edition sends it
 * to Kafka, the local edition passes it on inside the process. The call returns when the event is accepted, so a failure
 * reaches the caller (the services publish after the commit of their change).
 */
public interface EventPublisher {

    void publish(String topic, UUID key, Object event);
}
