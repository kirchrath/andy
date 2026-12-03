package de.kirchrath.andy.invoice.data.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.invoice.data.entity.LifeArea;
import de.kirchrath.andy.invoice.data.entity.Invoice;
import de.kirchrath.andy.invoice.data.entity.InvoiceSource;

public interface InvoiceRepository extends CrudRepository<Invoice, UUID>, PagingAndSortingRepository<Invoice, UUID> {

    Optional<Invoice> findBySourceAndSourceId(InvoiceSource source, UUID sourceId);

    List<Invoice> findByProjectId(UUID projectId);

    Page<Invoice> findByAreaIn(Collection<LifeArea> areas, Pageable pageable);

    List<Invoice> findByDueDateGreaterThanEqualAndDueDateLessThanAndAreaIn(
            OffsetDateTime from, OffsetDateTime to, Collection<LifeArea> areas, Sort sort);

    List<Invoice> findByDueDateGreaterThanEqualAndDueDateLessThanAndAreaInAndProjectId(
            OffsetDateTime from, OffsetDateTime to, Collection<LifeArea> areas, UUID projectId, Sort sort);
}
