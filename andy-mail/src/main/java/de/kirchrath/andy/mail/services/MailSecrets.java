package de.kirchrath.andy.mail.services;

import java.util.Optional;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import de.kirchrath.andy.platform.secrets.SecretStore;

/** The passwords of the IMAP accounts, one secret per account, kept by the shell and handed over to the secret store. */
@Component
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
public class MailSecrets {

    /** The name of the secret that holds the password of an account. */
    private static final String SECRET_PREFIX = "mail.";

    private final SecretStore secretStore;

    public MailSecrets(SecretStore secretStore) {
        this.secretStore = secretStore;
    }

    public Optional<String> password(String account) {
        return secretStore.get(SECRET_PREFIX + account);
    }
}
