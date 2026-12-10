package de.kirchrath.andy.platform.events;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.listener.RecordInterceptor;

import de.kirchrath.andy.platform.api.CurrentUser;

/**
 * Server edition: takes the tenant and the user of each record from its headers for the handler (see {@link EventTenant}
 * and {@link CurrentUser}).
 */
public class TenantHeaderRecordInterceptor implements RecordInterceptor<Object, Object> {

    private final EventTenant eventTenant;
    private final String header;
    private final CurrentUser currentUser;
    private final String userHeader;

    public TenantHeaderRecordInterceptor(EventTenant eventTenant, String header, CurrentUser currentUser,
            String userHeader) {
        this.eventTenant = eventTenant;
        this.header = header;
        this.currentUser = currentUser;
        this.userHeader = userHeader;
    }

    @Override
    public ConsumerRecord<Object, Object> intercept(ConsumerRecord<Object, Object> record, Consumer<Object, Object> consumer) {
        var value = record.headers().lastHeader(header);
        eventTenant.set(value == null ? null : UUID.fromString(new String(value.value(), StandardCharsets.UTF_8)));
        var user = record.headers().lastHeader(userHeader);
        currentUser.setEventUser(user == null ? null : new String(user.value(), StandardCharsets.UTF_8));
        return record;
    }

    @Override
    public void afterRecord(ConsumerRecord<Object, Object> record, Consumer<Object, Object> consumer) {
        eventTenant.clear();
        currentUser.clearEventUser();
    }
}
