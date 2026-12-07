package de.kirchrath.andy.platform.api;

import java.util.UUID;

/**
 * Envelope encryption of credentials: every tenant has its own data key, kept wrapped with the master key in the register;
 * deleting the tenant destroys it. Values are only readable in the tenant they were encrypted for.
 */
public interface TenantEncryption {

    /** A new data key for the tenant, wrapped with the master key, to be kept in the register. */
    String newWrappedDataKey(UUID tenantId);

    /** Encrypts with the data key of the tenant of the context. */
    String encrypt(String plaintext);

    /** Decrypts a value of the tenant of the context. */
    String decrypt(String ciphertext);
}
