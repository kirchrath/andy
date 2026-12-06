package de.kirchrath.andy.platform.events;

import de.kirchrath.andy.platform.api.EventHandler;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Handlers that record what they get; the same for both implementations of the event bus. */
public class ContractHandlers {

    private static final String TYPE = "spring.json.value.default.type=de.kirchrath.andy.platform.events.TestEvent";

    public final List<String> a = new CopyOnWriteArrayList<>();
    public final List<String> b = new CopyOnWriteArrayList<>();

    @EventHandler(topics = "contract_a", properties = TYPE)
    public void handleA(TestEvent event) {
        a.add(event.name());
    }

    @EventHandler(topics = "contract_b", properties = TYPE)
    public void handleB(TestEvent event) {
        b.add(event.name());
    }
}
