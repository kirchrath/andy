package de.kirchrath.andy.local;

import java.util.Map;

/** The port of each started service on the own computer, by its name without {@code andy-} (e.g. {@code task}). */
public record ServicePorts(Map<String, Integer> ports) {

    public ServicePorts {
        ports = Map.copyOf(ports);
    }

    /**
     * The service behind a path segment of {@code /api/}: {@code andy} is the service {@code andy}, {@code andy-<name>} the service
     * {@code <name>}.
     *
     * @return the service, or {@code null} if the segment belongs to none
     */
    public static String service(String segment) {
        if (segment.equals("andy")) {
            return segment;
        }
        return segment.startsWith("andy-") ? segment.substring("andy-".length()) : null;
    }

    /** @return the port, or {@code null} for an unknown service */
    public Integer of(String service) {
        return ports.get(service);
    }
}
