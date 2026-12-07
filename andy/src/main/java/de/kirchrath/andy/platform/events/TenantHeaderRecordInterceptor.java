package de.kirchrath.andy.platform.events;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.listener.RecordInterceptor;

/** Server edition: takes the tenant of each record from its header for the handler (see {@link EventTenant}). */
public class TenantHeaderRecordInterceptor implements RecordInterceptor<Object, Object> {

    private final EventTenant eventTenant;
    private final String header;

    public TenantHeaderRecordInterceptor(EventTenant eventTenant, String header) {
        this.eventTenant = eventTenant;
        this.header = header;
    }

    @Override
    public ConsumerRecord<Object, Object> intercept(ConsumerRecord<Object, Object> record, Consumer<Object, Object> consumer) {
        var value = record.headers().lastHeader(header);
        eventTenant.set(value == null ? null : UUID.fromString(new String(value.value(), StandardCharsets.UTF_8)));
        return record;
    }

    @Override
    public void afterRecord(ConsumerRecord<Object, Object> record, Consumer<Object, Object> consumer) {
        eventTenant.clear();
    }
}
