package de.kirchrath.andy.platform.api;

import java.util.Optional;

/** The OAuth applications of the tenant of the context, one per provider. */
public interface OAuthApplications {

    /** The application of the provider; empty if the tenant did not set one up. */
    Optional<OAuthApplication> find(OAuthProvider provider);

    /** @param clientSecret decrypted; null or blank for an application without one (a desktop application) */
    record OAuthApplication(String clientId, String clientSecret) {
    }
}
