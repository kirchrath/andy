package de.kirchrath.andy.contract.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

import lombok.With;

/** One tag of a contract; no audit fields and no optimistic lock, the tags of a contract are always replaced as a whole. */
public record ContractTag(@With @Id UUID id, UUID contractId, String tag) implements EntityWithId<ContractTag> {
}
