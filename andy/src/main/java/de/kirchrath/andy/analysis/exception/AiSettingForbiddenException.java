package de.kirchrath.andy.analysis.exception;

/** Only an owner of the tenant may do this. */
public class AiSettingForbiddenException extends RuntimeException {

    public AiSettingForbiddenException(String message) {
        super(message);
    }
}
