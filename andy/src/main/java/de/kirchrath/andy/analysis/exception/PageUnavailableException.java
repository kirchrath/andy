package de.kirchrath.andy.analysis.exception;

/** The page of a link cannot be read; the message says why and is shown at the failed input. */
public class PageUnavailableException extends RuntimeException {

    public PageUnavailableException(String message) {
        super(message);
    }
}
