package de.kirchrath.andy.mail.exception;

/** A file of a mail directory cannot be read or is not in the expected format. */
public class MailFileException extends RuntimeException {

    public MailFileException(String message, Throwable cause) {
        super(message, cause);
    }

    public MailFileException(String message) {
        super(message);
    }
}
