package de.kirchrath.andy.contract.services;

import de.kirchrath.andy.contract.api.ContractEventDto;
import de.kirchrath.andy.contract.api.ContractTaskEventDto;

/** Raised inside the transaction after a contract was created, changed or removed; sent to the event bus and the clients after the commit. */
public record ContractChangedEvent(ContractEventDto contract, ContractTaskEventDto task) {
}
