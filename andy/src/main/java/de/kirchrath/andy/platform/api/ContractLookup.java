package de.kirchrath.andy.platform.api;

import java.util.UUID;

/** Asks the contract module of the tenant of the context; implemented there, used by the modules whose elements belong to a contract. */
public interface ContractLookup {

    boolean exists(UUID id);
}
