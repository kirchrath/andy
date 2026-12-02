package de.kirchrath.andy.platform.ai;

/** The user has not chosen (or not completed) an AI provider for a life area yet (local edition). */
public class NoAiProviderException extends IllegalStateException {

    public NoAiProviderException(String message) {
        super(message);
    }
}
