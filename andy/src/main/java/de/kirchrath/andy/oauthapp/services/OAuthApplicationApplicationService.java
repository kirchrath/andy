package de.kirchrath.andy.oauthapp.services;

import java.util.Optional;

import org.springframework.stereotype.Service;

import de.kirchrath.andy.oauthapp.dto.OAuthApplicationDto;
import de.kirchrath.andy.oauthapp.dto.OAuthApplicationListDto;
import de.kirchrath.andy.oauthapp.dto.OAuthApplicationUpdateDto;
import de.kirchrath.andy.oauthapp.dto.OAuthProviderDto;
import de.kirchrath.andy.platform.api.OAuthApplications;
import de.kirchrath.andy.platform.api.OAuthProvider;
import de.kirchrath.andy.platform.api.TenantRole;

@Service
public class OAuthApplicationApplicationService {

    private final OAuthApplicationDomainService domainService;

    public OAuthApplicationApplicationService(OAuthApplicationDomainService domainService) {
        this.domainService = domainService;
    }

    public OAuthApplicationListDto list(TenantRole role) {
        return domainService.list(role);
    }

    public OAuthApplicationDto save(OAuthProviderDto provider, OAuthApplicationUpdateDto update, TenantRole role) {
        return domainService.save(provider, update, role);
    }

    public void delete(OAuthProviderDto provider, TenantRole role) {
        domainService.delete(provider, role);
    }

    public Optional<OAuthApplications.OAuthApplication> find(OAuthProvider provider) {
        return domainService.find(provider);
    }
}
