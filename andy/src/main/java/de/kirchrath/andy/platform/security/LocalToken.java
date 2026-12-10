package de.kirchrath.andy.platform.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** The secret that the user interface of the local edition presents with every request. */
public final class LocalToken {

    private final String value;

    public LocalToken(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    /** Compares without telling from the time how much of the token was right. */
    public boolean matches(String presented) {
        return presented != null
                && MessageDigest.isEqual(
                        presented.getBytes(StandardCharsets.UTF_8), value.getBytes(StandardCharsets.UTF_8));
    }
}
