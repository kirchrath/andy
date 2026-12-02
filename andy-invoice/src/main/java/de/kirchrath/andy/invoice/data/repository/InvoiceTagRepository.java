package de.kirchrath.andy.invoice.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.CrudRepository;

import de.kirchrath.andy.invoice.data.entity.InvoiceTag;

public interface InvoiceTagRepository extends CrudRepository<InvoiceTag, UUID> {

    List<InvoiceTag> findByInvoiceId(UUID invoiceId);

    List<InvoiceTag> findByInvoiceIdIn(Collection<UUID> invoiceIds);

    List<InvoiceTag> findByTag(String tag);

    void deleteByInvoiceId(UUID invoiceId);
}
