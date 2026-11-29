package de.kirchrath.andy.kafka.exception;

/** A foreign cluster cannot be read, e.g. because it is not reachable or refuses the credentials. */
public class ClusterPollException extends RuntimeException {

    public ClusterPollException(String message, Throwable cause) {
        super(message, cause);
    }
}
