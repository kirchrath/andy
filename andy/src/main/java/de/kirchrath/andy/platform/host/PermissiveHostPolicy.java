package de.kirchrath.andy.platform.host;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.HostPolicy;

/** Only for the end-to-end environment (`app.allow-private-hosts=true`), where the test servers are in the private network. */
@Component
@Primary
@ConditionalOnProperty(prefix = "app", name = "allow-private-hosts", havingValue = "true")
public class PermissiveHostPolicy implements HostPolicy {

    @Override
    public void check(String host) {
        // Nothing to check.
    }

    @Override
    public boolean allowsScheme(String scheme) {
        return HostPolicy.super.allowsScheme(scheme) || "http".equalsIgnoreCase(scheme);
    }
}
