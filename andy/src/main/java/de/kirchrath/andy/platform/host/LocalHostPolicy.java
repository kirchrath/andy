package de.kirchrath.andy.platform.host;

import de.kirchrath.andy.platform.api.HostPolicy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** The local edition runs on the computer of its user: every host is fine, e.g. a mail server in the home network. */
@Component
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
public class LocalHostPolicy implements HostPolicy {

    @Override
    public void check(String host) {
        // Nothing to check.
    }
}
