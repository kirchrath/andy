package de.kirchrath.andy.admin.services;

import java.util.Optional;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * The user the current thread works for: the user of an event being handled (header {@code andy-user}), otherwise the
 * signed-in user of the request (its {@code sub}); none for the work of the system itself (schedulers, reports).
 */
@Component
public class CurrentUser {

    /** The auditor of changes made without a user. */
    public static final String SYSTEM = "system";

    private final ThreadLocal<Optional<String>> eventUser = new ThreadLocal<>();

    public Optional<String> id() {
        var fromEvent = eventUser.get();
        if (fromEvent != null) {
            return fromEvent;
        }
        return SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token
                ? Optional.of(token.getName())
                : Optional.empty();
    }

    /** Who made a change, for {@code createdBy} and {@code lastModifiedBy}. */
    public String auditor() {
        return id().orElse(SYSTEM);
    }

    /** Runs the work of an event for its user; an event without user runs without one (also for its own events). */
    public void runAs(String user, Runnable action) {
        var previous = eventUser.get();
        eventUser.set(Optional.ofNullable(user));
        try {
            action.run();
        } finally {
            if (previous == null) {
                eventUser.remove();
            } else {
                eventUser.set(previous);
            }
        }
    }
}
