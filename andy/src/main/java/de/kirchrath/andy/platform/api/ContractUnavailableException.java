package de.kirchrath.andy.platform.api;

import java.util.UUID;

/** The contract given for an element does not exist; a client error. */
public class ContractUnavailableException extends RuntimeException {

    public ContractUnavailableException(UUID id) {
        super("Contract " + id + " does not exist");
    }
}
