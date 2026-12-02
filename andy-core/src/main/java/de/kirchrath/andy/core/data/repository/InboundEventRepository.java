package de.kirchrath.andy.core.data.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.core.data.entity.EventSource;
import de.kirchrath.andy.core.data.entity.InboundEvent;
import de.kirchrath.andy.core.data.entity.InboundEventStatus;
import de.kirchrath.andy.core.data.entity.LifeArea;

public interface InboundEventRepository
        extends CrudRepository<InboundEvent, UUID>, PagingAndSortingRepository<InboundEvent, UUID> {

    List<InboundEvent> findByStatusOrderByCreatedDateAsc(InboundEventStatus status, Limit limit);

    /** The inbound events of the given areas in this status, oldest first. */
    List<InboundEvent> findByStatusAndAreaInOrderByCreatedDateAsc(
            InboundEventStatus status, Collection<LifeArea> areas, Limit limit);

    List<InboundEvent> findByStatusAndAreaOrderByCreatedDateAsc(InboundEventStatus status, LifeArea area);

    Page<InboundEvent> findByAreaIn(Collection<LifeArea> areas, Pageable pageable);

    boolean existsBySourceAndSourceId(EventSource source, UUID sourceId);
}
