package de.kirchrath.andy.contract.api;

import java.util.List;

/** Reads the contracts of the tenant of the context as events; implemented in the contract module, used to build the graph anew. */
public interface ContractEventSource {

    List<ContractEventDto> events();
}
