package de.kirchrath.andy.source.outbound;

import java.net.URI;

/** The address of a calendar with the decrypted password; it is not shown by {@code toString}. */
public record CaldavAccount(String name, URI url, String username, String password) {

    @Override
    public String toString() {
        return "CaldavAccount[name=" + name + ", url=" + url.getHost() + "]";
    }
}
