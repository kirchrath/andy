package de.kirchrath.andy.core.exception;

/** A life area has no (complete) AI provider, so its inputs cannot be analyzed yet. */
public class AiNotConfiguredException extends IllegalStateException {

    public AiNotConfiguredException(String message) {
        super(message);
    }
}
