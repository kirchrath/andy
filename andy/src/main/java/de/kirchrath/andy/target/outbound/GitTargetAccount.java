package de.kirchrath.andy.target.outbound;

import java.net.URI;

/** The address of a Git repository with the decrypted token; it is not shown by {@code toString}. */
public record GitTargetAccount(String name, URI url, String username, String password) {

    @Override
    public String toString() {
        return "GitTargetAccount[name=" + name + ", url=" + url.getHost() + "]";
    }
}
