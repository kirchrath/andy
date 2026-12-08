package de.kirchrath.andy.target.inbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.OAuthConnectionHandler;
import de.kirchrath.andy.platform.api.OAuthState;
import de.kirchrath.andy.target.services.TargetApplicationService;
import de.kirchrath.andy.target.services.TargetDomainService;

/** Completes the connection of a target at Google after the consent. */
@Component
public class TargetOAuthHandler implements OAuthConnectionHandler {

    private final TargetApplicationService applicationService;

    public TargetOAuthHandler(TargetApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @Override
    public String purpose() {
        return TargetDomainService.PURPOSE;
    }

    @Override
    public void complete(OAuthState.Content content, String code) {
        applicationService.completeConnection(content, code);
    }
}
