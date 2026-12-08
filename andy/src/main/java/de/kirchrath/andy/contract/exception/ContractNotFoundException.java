package de.kirchrath.andy.contract.exception;

import java.util.UUID;

public class ContractNotFoundException extends RuntimeException {

    public ContractNotFoundException(UUID id) {
        super("Contract " + id + " not found");
    }
}
