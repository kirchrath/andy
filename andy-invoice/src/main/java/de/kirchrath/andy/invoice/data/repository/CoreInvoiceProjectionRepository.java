package de.kirchrath.andy.invoice.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.invoice.data.entity.CoreInvoiceProjection;

public interface CoreInvoiceProjectionRepository extends CrudRepository<CoreInvoiceProjection, UUID> {

    Optional<CoreInvoiceProjection> findByCoreInvoiceId(UUID coreInvoiceId);
}
