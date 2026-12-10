package de.kirchrath.andy.platform.crypto;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256-GCM with a random IV per value. A value is stored as {@code <key version>:<Base64 of IV and ciphertext>}, so the
 * keys can be rotated later; the associated data binds it to its tenant.
 */
class AesGcm {

    static final String VERSION = "1";

    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final String SEPARATOR = ":";

    private final SecureRandom random = new SecureRandom();

    String encrypt(byte[] key, byte[] plaintext, byte[] associatedData) {
        var iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        try {
            var cipher = cipher(Cipher.ENCRYPT_MODE, key, iv, associatedData);
            var ciphertext = cipher.doFinal(plaintext);
            var value = ByteBuffer.allocate(iv.length + ciphertext.length).put(iv).put(ciphertext).array();
            return VERSION + SEPARATOR + Base64.getEncoder().encodeToString(value);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encryption failed", e);
        }
    }

    byte[] decrypt(byte[] key, String value, byte[] associatedData) {
        var parts = value.split(SEPARATOR, 2);
        if (parts.length != 2 || !VERSION.equals(parts[0])) {
            throw new IllegalArgumentException("Unknown format of an encrypted value");
        }
        var bytes = Base64.getDecoder().decode(parts[1]);
        if (bytes.length <= IV_BYTES) {
            throw new IllegalArgumentException("Encrypted value too short");
        }
        var buffer = ByteBuffer.wrap(bytes);
        var iv = new byte[IV_BYTES];
        buffer.get(iv);
        var ciphertext = new byte[buffer.remaining()];
        buffer.get(ciphertext);
        try {
            return cipher(Cipher.DECRYPT_MODE, key, iv, associatedData).doFinal(ciphertext);
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Encrypted value cannot be decrypted with this key", e);
        }
    }

    byte[] newKey() {
        var key = new byte[CryptoProperties.KEY_BYTES];
        random.nextBytes(key);
        return key;
    }

    private Cipher cipher(int mode, byte[] key, byte[] iv, byte[] associatedData) throws GeneralSecurityException {
        var cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(mode, new SecretKeySpec(key, ALGORITHM), new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(associatedData);
        return cipher;
    }
}
