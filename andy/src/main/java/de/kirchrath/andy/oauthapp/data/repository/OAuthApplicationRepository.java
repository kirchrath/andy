package de.kirchrath.andy.oauthapp.data.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.ListCrudRepository;

import de.kirchrath.andy.oauthapp.data.entity.OAuthApplication;
import de.kirchrath.andy.platform.api.OAuthProvider;

public interface OAuthApplicationRepository extends ListCrudRepository<OAuthApplication, UUID> {

    Optional<OAuthApplication> findByProvider(OAuthProvider provider);
}
