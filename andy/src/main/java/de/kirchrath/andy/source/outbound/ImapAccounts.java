package de.kirchrath.andy.source.outbound;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.source.data.entity.Source;

/** The account to sign in to the mail server with: the stored password, or a fresh access token of an OAuth source. */
@Component
public class ImapAccounts {

    private final TenantEncryption encryption;
    private final OAuthClient oauthClient;

    public ImapAccounts(TenantEncryption encryption, OAuthClient oauthClient) {
        this.encryption = encryption;
        this.oauthClient = oauthClient;
    }

    public ImapAccount of(Source source) {
        var secret = encryption.decrypt(source.password());
        var oauth = source.type().isOAuth();
        return new ImapAccount(source.name(), source.host(), source.port(), source.username(),
                oauth ? oauthClient.accessToken(source.type(), secret) : secret, source.mailbox(), oauth);
    }
}
