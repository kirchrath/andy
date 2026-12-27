package de.kirchrath.andy.platform.push;

import java.util.UUID;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;

import de.kirchrath.andy.platform.api.Push;
import de.kirchrath.andy.platform.api.TenantContext;
import tools.jackson.databind.json.JsonMapper;

/**
 * Server edition: every browser is connected to one of the running instances, so a signal goes to the browsers of this
 * instance and through Kafka to the other instances, which pass it on to theirs.
 */
public class BroadcastPush implements Push {

    private final UUID instance = UUID.randomUUID();
    private final Push local;
    private final KafkaTemplate<UUID, Object> kafkaTemplate;
    private final TenantContext context;
    private final JsonMapper jsonMapper;
    private final String topic;

    public BroadcastPush(Push local, KafkaTemplate<UUID, Object> kafkaTemplate, TenantContext context, JsonMapper jsonMapper,
            String topic) {
        this.local = local;
        this.kafkaTemplate = kafkaTemplate;
        this.context = context;
        this.jsonMapper = jsonMapper;
        this.topic = topic;
    }

    /** Its own consumer group, so that every instance gets every signal. */
    public String consumerGroup() {
        return "andy-push-" + instance;
    }

    @Override
    public void toTenant(String path, Object signal) {
        local.toTenant(path, signal);
        broadcast(null, path, signal);
    }

    @Override
    public void toUser(String user, String path, Object signal) {
        local.toUser(user, path, signal);
        broadcast(user, path, signal);
    }

    /** Signals that were sent before this instance started are of no use: the browsers load the data when they connect. */
    @KafkaListener(topics = "${app.kafka.topics.push}", groupId = "#{__listener.consumerGroup()}", properties = {
            "auto.offset.reset=latest",
            "spring.json.value.default.type=de.kirchrath.andy.platform.push.PushBroadcast"})
    public void receive(PushBroadcast broadcast) {
        if (instance.equals(broadcast.instance())) {
            return;
        }
        context.runInTenant(broadcast.tenantId(), () -> {
            if (broadcast.user() == null) {
                local.toTenant(broadcast.path(), broadcast.signal());
            } else {
                local.toUser(broadcast.user(), broadcast.path(), broadcast.signal());
            }
        });
    }

    private void broadcast(String user, String path, Object signal) {
        var tenantId = context.tenantId().orElseThrow();
        kafkaTemplate.send(topic, tenantId,
                new PushBroadcast(instance, tenantId, user, path, jsonMapper.valueToTree(signal)));
    }
}
