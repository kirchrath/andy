package de.kirchrath.andy.webpush.exception;

/** The address of the push service may not be used (not https, a host of the server's network, or with credentials). */
public class InvalidWebPushSubscriptionException extends RuntimeException {

    public InvalidWebPushSubscriptionException(String message) {
        super(message);
    }
}
