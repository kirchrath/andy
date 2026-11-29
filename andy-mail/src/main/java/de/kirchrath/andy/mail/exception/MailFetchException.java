package de.kirchrath.andy.mail.exception;

public class MailFetchException extends RuntimeException {

    public MailFetchException(String message, Throwable cause) {
        super(message, cause);
    }
}
