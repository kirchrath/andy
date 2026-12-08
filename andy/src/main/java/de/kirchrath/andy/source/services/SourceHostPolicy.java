package de.kirchrath.andy.source.services;

/** Which hosts the service may connect to for a source; differs between server and local edition. */
public interface SourceHostPolicy {

    /** @throws de.kirchrath.andy.source.exception.InvalidSourceHostException if the host may not be used */
    void check(String host);
}
