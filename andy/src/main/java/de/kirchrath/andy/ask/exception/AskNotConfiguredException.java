package de.kirchrath.andy.ask.exception;

/** The tenant has no usable AI provider, so there is nobody to answer. */
public class AskNotConfiguredException extends RuntimeException {

    public AskNotConfiguredException() {
        super("The tenant has no AI provider configured");
    }
}
