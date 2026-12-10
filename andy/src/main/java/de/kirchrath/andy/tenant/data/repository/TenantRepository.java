package de.kirchrath.andy.tenant.data.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.tenant.data.entity.Tenant;
import de.kirchrath.andy.tenant.data.entity.TenantState;

public interface TenantRepository extends ListCrudRepository<Tenant, UUID> {

    List<Tenant> findAllByStatus(TenantState status);
}
