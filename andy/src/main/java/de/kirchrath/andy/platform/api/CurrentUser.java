package de.kirchrath.andy.platform.api;

import java.util.Optional;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The user the current thread works for: while an event is handled the user of the event (header {@code andy-user}, none
 * if it has none), otherwise the signed-in user of the request (the {@code sub} of the token; {@code local} in the local
 * edition). Schedulers and the start work without a user. Events published meanwhile carry this user on.
 */
public class CurrentUser {

    /** The auditor of changes made without a user. */
    public static final String SYSTEM = "system";

    private final ThreadLocal<Optional<String>> eventUser = new ThreadLocal<>();

    public Optional<String> id() {
        var fromEvent = eventUser.get();
        if (fromEvent != null) {
            return fromEvent;
        }
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null || authentication instanceof AnonymousAuthenticationToken
                ? Optional.empty()
                : Optional.of(authentication.getName());
    }

    /** Who made a change, for {@code createdBy} and {@code lastModifiedBy}. */
    public String auditor() {
        return id().orElse(SYSTEM);
    }

    /** The event bus sets the user of the event before its handler runs (none: the event has no user). */
    public void setEventUser(String user) {
        eventUser.set(Optional.ofNullable(user));
    }

    /** The event bus clears the user of the event after its handler ran. */
    public void clearEventUser() {
        eventUser.remove();
    }
}
