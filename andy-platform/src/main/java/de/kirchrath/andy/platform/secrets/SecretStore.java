package de.kirchrath.andy.platform.secrets;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The secrets (API keys, passwords) of the local edition, kept <b>in memory only</b>. They are not stored by the services: the
 * shell of the application keeps them in the key chain of the operating system and hands them over after every start (see
 * {@link SecretController}).
 */
public class SecretStore {

    private final Map<String, String> secrets = new ConcurrentHashMap<>();

    public void put(String name, String value) {
        secrets.put(name, value);
    }

    public Optional<String> get(String name) {
        return Optional.ofNullable(secrets.get(name));
    }

    public boolean remove(String name) {
        return secrets.remove(name) != null;
    }

    /** The names of the secrets that are set, never their values. */
    public Set<String> names() {
        return new TreeSet<>(secrets.keySet());
    }
}
