package de.kirchrath.andy.local;

import java.util.Map;

/** The port of each started service on the own computer, by its name without {@code andy-} (e.g. {@code task}). */
public record ServicePorts(Map<String, Integer> ports) {

    public ServicePorts {
        ports = Map.copyOf(ports);
    }

    /** @return the port, or {@code null} for an unknown service */
    public Integer of(String service) {
        return ports.get(service);
    }
}
