package de.kirchrath.andy.webpush.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.webpush.data.entity.WebPushKey;

public interface WebPushKeyRepository extends ListCrudRepository<WebPushKey, UUID> {

    /** The key pair of the tenant; the table has at most one row. */
    default Optional<WebPushKey> findKey() {
        return findAll().stream().findFirst();
    }
}
