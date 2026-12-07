package de.kirchrath.andy.admin.data.repository;

import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import de.kirchrath.andy.admin.data.entity.Tenant;

public interface TenantRepository extends ListCrudRepository<Tenant, UUID>, PagingAndSortingRepository<Tenant, UUID> {
}
