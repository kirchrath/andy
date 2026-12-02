package de.kirchrath.andy.core.exception;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Only an inbound event whose analysis failed can be analyzed again. */
@ResponseStatus(HttpStatus.CONFLICT)
public class InboundEventNotFailedException extends RuntimeException {

    public InboundEventNotFailedException(UUID inboundEventId) {
        super("The analysis of inbound event " + inboundEventId + " has not failed");
    }
}
