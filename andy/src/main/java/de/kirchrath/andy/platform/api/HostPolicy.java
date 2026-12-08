package de.kirchrath.andy.platform.api;

/** Which hosts the service may connect to for a source; differs between server and local edition. */
public interface HostPolicy {

    /** @throws de.kirchrath.andy.platform.api.HostNotAllowedException if the host may not be used */
    void check(String host);
}
