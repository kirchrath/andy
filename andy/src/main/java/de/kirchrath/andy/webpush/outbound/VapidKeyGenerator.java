package de.kirchrath.andy.webpush.outbound;

import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;

import org.springframework.stereotype.Component;
import de.kirchrath.andy.platform.api.ServerEdition;

/** Makes the P-256 key pairs of VAPID, in the form browsers and push services use: base64url of the point (65 bytes) and of the scalar (32 bytes). */
@Component
@ServerEdition
public class VapidKeyGenerator {

    private static final int COORDINATE_BYTES = 32;

    private final String algorithm;

    @org.springframework.beans.factory.annotation.Autowired
    public VapidKeyGenerator() {
        this("EC");
    }

    public VapidKeyGenerator(String algorithm) {
        this.algorithm = algorithm;
    }

    public record Pair(String publicKey, String privateKey) {
    }

    public Pair generate() {
        try {
            var generator = KeyPairGenerator.getInstance(algorithm);
            generator.initialize(new ECGenParameterSpec("secp256r1"));
            var pair = generator.generateKeyPair();
            var point = ((ECPublicKey) pair.getPublic()).getW();
            var encoded = new byte[1 + 2 * COORDINATE_BYTES];
            encoded[0] = 0x04;
            System.arraycopy(fixed(point.getAffineX()), 0, encoded, 1, COORDINATE_BYTES);
            System.arraycopy(fixed(point.getAffineY()), 0, encoded, 1 + COORDINATE_BYTES, COORDINATE_BYTES);
            var encoder = Base64.getUrlEncoder().withoutPadding();
            return new Pair(encoder.encodeToString(encoded), encoder.encodeToString(fixed(((ECPrivateKey) pair.getPrivate()).getS())));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("The VAPID keys could not be made", e);
        }
    }

    private static byte[] fixed(BigInteger value) {
        var bytes = value.toByteArray();
        var result = new byte[COORDINATE_BYTES];
        var length = Math.min(bytes.length, COORDINATE_BYTES);
        System.arraycopy(bytes, bytes.length - length, result, COORDINATE_BYTES - length, length);
        return result;
    }
}
