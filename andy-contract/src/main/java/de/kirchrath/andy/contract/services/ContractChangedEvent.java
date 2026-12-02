package de.kirchrath.andy.contract.services;

import de.kirchrath.andy.contract.dto.ContractEventDto;

/** Published within the transaction after a contract was created or changed; sent to Kafka and clients after commit. */
public record ContractChangedEvent(ContractEventDto contract) {
}
