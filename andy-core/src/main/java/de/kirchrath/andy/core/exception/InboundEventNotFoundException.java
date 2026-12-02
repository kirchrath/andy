package de.kirchrath.andy.core.exception;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class InboundEventNotFoundException extends RuntimeException {

    public InboundEventNotFoundException(UUID inboundEventId) {
        super("Inbound event " + inboundEventId + " does not exist");
    }
}
