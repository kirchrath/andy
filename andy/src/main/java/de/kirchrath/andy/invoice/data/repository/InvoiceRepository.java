package de.kirchrath.andy.invoice.data.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.invoice.data.entity.Invoice;

public interface InvoiceRepository extends ListCrudRepository<Invoice, UUID> {

    List<Invoice> findByContractId(UUID contractId);
}
