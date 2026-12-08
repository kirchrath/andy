package de.kirchrath.andy.contract.services;

import de.kirchrath.andy.platform.api.ElementTaskEventDto;

/** Raised inside the transaction when only the task to cancel a contract is sent again, e.g. because a new term began. */
public record ContractTaskChangedEvent(ElementTaskEventDto task) {
}
