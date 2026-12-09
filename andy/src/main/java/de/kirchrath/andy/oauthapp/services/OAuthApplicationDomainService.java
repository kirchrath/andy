package de.kirchrath.andy.oauthapp.services;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.oauthapp.converter.OAuthApplicationConverter;
import de.kirchrath.andy.oauthapp.data.entity.OAuthApplication;
import de.kirchrath.andy.oauthapp.data.repository.OAuthApplicationRepository;
import de.kirchrath.andy.oauthapp.dto.OAuthApplicationDto;
import de.kirchrath.andy.oauthapp.dto.OAuthApplicationListDto;
import de.kirchrath.andy.oauthapp.dto.OAuthApplicationUpdateDto;
import de.kirchrath.andy.oauthapp.dto.OAuthProviderDto;
import de.kirchrath.andy.oauthapp.exception.OAuthApplicationForbiddenException;
import de.kirchrath.andy.oauthapp.exception.OAuthApplicationNotFoundException;
import de.kirchrath.andy.platform.api.OAuthApplications;
import de.kirchrath.andy.platform.api.OAuthProvider;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.platform.api.TenantRole;

/** The OAuth applications of the tenant of the context; only an owner may see and change them. */
@Service
@Transactional
public class OAuthApplicationDomainService {

    private final OAuthApplicationRepository repository;
    private final OAuthApplicationConverter converter;
    private final TenantEncryption encryption;

    public OAuthApplicationDomainService(OAuthApplicationRepository repository, OAuthApplicationConverter converter,
            TenantEncryption encryption) {
        this.repository = repository;
        this.converter = converter;
        this.encryption = encryption;
    }

    @Transactional(readOnly = true)
    public OAuthApplicationListDto list(TenantRole role) {
        checkOwner(role);
        return converter.toListDto(repository.findAll());
    }

    /** Sets the application; without a new secret the one set before stays. */
    public OAuthApplicationDto save(OAuthProviderDto providerDto, OAuthApplicationUpdateDto update, TenantRole role) {
        checkOwner(role);
        var provider = converter.toProvider(providerDto);
        var application = repository.findByProvider(provider)
                .orElseGet(() -> OAuthApplication.builder().provider(provider).build());
        var secret = update.clientSecret() == null || update.clientSecret().isBlank()
                ? application.clientSecret() : encryption.encrypt(update.clientSecret().trim());
        return converter.toDto(repository.save(
                application.toBuilder().clientId(update.clientId().trim()).clientSecret(secret).build()));
    }

    public void delete(OAuthProviderDto provider, TenantRole role) {
        checkOwner(role);
        repository.delete(repository.findByProvider(converter.toProvider(provider)).orElseThrow(
                () -> new OAuthApplicationNotFoundException("The tenant has no application at " + provider)));
    }

    /** The application for the sign-in, with the secret decrypted. */
    @Transactional(readOnly = true)
    public Optional<OAuthApplications.OAuthApplication> find(OAuthProvider provider) {
        return repository.findByProvider(provider).map(application -> new OAuthApplications.OAuthApplication(
                application.clientId(),
                application.clientSecret() == null ? null : encryption.decrypt(application.clientSecret())));
    }

    private static void checkOwner(TenantRole role) {
        if (role != TenantRole.OWNER) {
            throw new OAuthApplicationForbiddenException("Only an owner may see and change the OAuth applications");
        }
    }
}
