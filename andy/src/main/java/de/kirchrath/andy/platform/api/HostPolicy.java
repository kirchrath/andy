package de.kirchrath.andy.platform.api;

/** Which hosts the service may connect to for a source; differs between server and local edition. */
public interface HostPolicy {

    /** @throws de.kirchrath.andy.platform.api.HostNotAllowedException if the host may not be used */
    void check(String host);

    /** Whether an address of a target may have this scheme: https only, except in the end-to-end environment. */
    default boolean allowsScheme(String scheme) {
        return "https".equalsIgnoreCase(scheme);
    }
}
