package de.kirchrath.andy.source.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.OAuthConnectionHandler;
import de.kirchrath.andy.platform.api.OAuthState;
import de.kirchrath.andy.source.services.SourceApplicationService;
import de.kirchrath.andy.source.services.SourceDomainService;

/** Completes the connection of a source after the consent. */
@Component
public class SourceOAuthHandler implements OAuthConnectionHandler {

    private final SourceApplicationService applicationService;

    public SourceOAuthHandler(SourceApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public String purpose() {
        return SourceDomainService.PURPOSE;
    }

    @Override
    public void complete(OAuthState.Content content, String code) {
        applicationService.completeConnection(content, code);
    }
}
