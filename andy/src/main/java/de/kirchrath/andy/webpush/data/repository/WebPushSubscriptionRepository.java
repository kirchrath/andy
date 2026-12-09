package de.kirchrath.andy.webpush.data.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.webpush.data.entity.WebPushSubscription;

public interface WebPushSubscriptionRepository extends ListCrudRepository<WebPushSubscription, UUID> {

    List<WebPushSubscription> findByOwner(String owner);

    Optional<WebPushSubscription> findByEndpoint(String endpoint);

    void deleteByEndpoint(String endpoint);
}
