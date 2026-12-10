package de.kirchrath.andy.analysis.exception;

/** The tenant has no AI setting yet. */
public class AiSettingNotFoundException extends RuntimeException {

    public AiSettingNotFoundException(String message) {
        super(message);
    }
}
