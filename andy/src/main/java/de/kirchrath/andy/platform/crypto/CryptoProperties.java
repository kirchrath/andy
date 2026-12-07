package de.kirchrath.andy.platform.crypto;

import java.util.Base64;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param masterKey the master key that wraps the data keys of the tenants: 32 bytes (AES-256), Base64; in the server
 *                  edition a Docker secret, in the local edition set by the shell from the key chain. Without it andy
 *                  does not start.
 */
@ConfigurationProperties("app.crypto")
public record CryptoProperties(String masterKey) {

    static final int KEY_BYTES = 32;

    public CryptoProperties {
        if (masterKey == null || masterKey.isBlank()) {
            throw new IllegalArgumentException("app.crypto.master-key is missing");
        }
        byte[] key;
        try {
            key = Base64.getDecoder().decode(masterKey.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("app.crypto.master-key is no Base64", e);
        }
        if (key.length != KEY_BYTES) {
            throw new IllegalArgumentException("app.crypto.master-key must have " + KEY_BYTES + " bytes");
        }
    }

    byte[] masterKeyBytes() {
        return Base64.getDecoder().decode(masterKey.trim());
    }
}
