package de.kirchrath.andy.contract.data.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;

import lombok.With;

/**
 * Last processed version of a contract from andy-core. {@code version} is the version of the core event, not an
 * optimistic lock: only events with a newer version are processed further.
 */
public record CoreContractProjection(@With @Id UUID id, UUID coreContractId, @With Long version)
        implements EntityWithId<CoreContractProjection> {
}
