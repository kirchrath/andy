package de.kirchrath.andy.target.outbound;

import java.net.URI;

/** The address of a calendar with the decrypted password; it is not shown by {@code toString}. */
public record CaldavTargetAccount(String name, URI url, String username, String password) {

    @Override
    public String toString() {
        return "CaldavTargetAccount[name=" + name + ", url=" + url.getHost() + "]";
    }
}
