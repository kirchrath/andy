package de.kirchrath.andy.oauthapp.inbound;

import java.util.Optional;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.oauthapp.services.OAuthApplicationApplicationService;
import de.kirchrath.andy.platform.api.OAuthApplications;
import de.kirchrath.andy.platform.api.OAuthProvider;

@Component
public class OAuthApplicationsProvider implements OAuthApplications {

    private final OAuthApplicationApplicationService applicationService;

    public OAuthApplicationsProvider(OAuthApplicationApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public Optional<OAuthApplication> find(OAuthProvider provider) {
        return applicationService.find(provider);
    }
}
