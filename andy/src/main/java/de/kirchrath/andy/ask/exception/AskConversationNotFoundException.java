package de.kirchrath.andy.ask.exception;

import java.util.UUID;

/** The conversation does not exist or belongs to another member. */
public class AskConversationNotFoundException extends RuntimeException {

    public AskConversationNotFoundException(UUID id) {
        super("Conversation " + id + " not found");
    }
}
