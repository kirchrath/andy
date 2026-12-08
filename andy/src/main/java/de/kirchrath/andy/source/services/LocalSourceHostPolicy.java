package de.kirchrath.andy.source.services;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** The local edition runs on the computer of its user: every host is fine, e.g. a mail server in the home network. */
@Component
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
public class LocalSourceHostPolicy implements SourceHostPolicy {

    @Override
    public void check(String host) {
        // Nothing to check.
    }
}
