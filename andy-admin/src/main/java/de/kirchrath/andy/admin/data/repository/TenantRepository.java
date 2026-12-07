package de.kirchrath.andy.admin.data.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.admin.data.entity.Tenant;
import de.kirchrath.andy.admin.data.entity.TenantStatus;

public interface TenantRepository extends ListCrudRepository<Tenant, UUID>, PagingAndSortingRepository<Tenant, UUID> {

    List<Tenant> findAllByStatusAndDeleteAfterLessThanEqual(TenantStatus status, OffsetDateTime deleteAfter);
}
