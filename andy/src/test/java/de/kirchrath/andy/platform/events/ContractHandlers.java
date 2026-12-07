package de.kirchrath.andy.platform.events;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import de.kirchrath.andy.platform.api.EventHandler;
import de.kirchrath.andy.platform.api.TenantContext;

/**
 * Handlers that record what they get and in which tenant they ran; the same for both implementations of the event bus. The
 * bean is a proxy (see EventHandlerTenantPostProcessor), so the records are read through methods, not fields.
 */
public class ContractHandlers {

    private static final String TYPE = "spring.json.value.default.type=de.kirchrath.andy.platform.events.TestEvent";

    /** An event and the tenant of the context its handler ran in (empty: global). */
    public record Received(String name, Optional<UUID> tenantId) {
    }

    private final List<String> a = new CopyOnWriteArrayList<>();
    private final List<String> b = new CopyOnWriteArrayList<>();
    private final List<Received> received = new CopyOnWriteArrayList<>();

    private final TenantContext context;

    public ContractHandlers(TenantContext context) {
        this.context = context;
    }

    public List<String> a() {
        return a;
    }

    public List<String> b() {
        return b;
    }

    public List<Received> received() {
        return received;
    }

    @EventHandler(topics = "contract_a", retryTopic = "andy_platform_contract_a_retry", properties = TYPE)
    public void handleA(TestEvent event) {
        a.add(event.name());
        received.add(new Received(event.name(), context.current()));
    }

    @EventHandler(topics = "contract_b", retryTopic = "andy_platform_contract_b_retry", properties = TYPE)
    public void handleB(TestEvent event) {
        b.add(event.name());
    }

    @EventHandler(topics = "contract_global", retryTopic = "andy_platform_contract_global_retry", properties = TYPE,
            global = true)
    public void handleGlobal(TestEvent event) {
        received.add(new Received(event.name(), context.current()));
    }
}
