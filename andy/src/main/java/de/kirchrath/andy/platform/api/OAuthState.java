package de.kirchrath.andy.platform.api;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;


/**
 * The state that travels through the browser while a member gives the consent: tenant, what is connected (a source or a target, {@code purpose}) and member, valid for a short
 * time and signed, so that the callback (which carries no sign-in) can trust it.
 */
@Component
public class OAuthState {

    private static final String ALGORITHM = "HmacSHA256";

    private final OAuthProperties properties;
    private final TimeProvider timeProvider;

    public OAuthState(OAuthProperties properties, TimeProvider timeProvider) {
        this.properties = properties;
        this.timeProvider = timeProvider;
    }

    /**
     * @param purpose what is connected, e.g. {@code source}; the handler of the purpose completes the connection
     * @param subjectId the id of what is connected
     * @param owner the {@code sub} of the member who connects it
     * @param codeVerifier the PKCE verifier of the state (see {@link #codeVerifier})
     */
    public record Content(UUID tenantId, String purpose, UUID subjectId, String owner, String codeVerifier) {
    }

    public String create(UUID tenantId, String purpose, UUID subjectId, String owner) {
        var expiry = timeProvider.now().plus(properties.stateValidity()).toEpochSecond();
        var payload = tenantId + "|" + subjectId + "|" + expiry + "|" + purpose + "|" + owner;
        var encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return encoded + "." + sign(encoded);
    }

    /** Empty if the state was not made here, was changed or is too old (a signed state is always well formed). */
    public Optional<Content> verify(String state) {
        if (state == null || properties.stateSecret() == null) {
            return Optional.empty();
        }
        var parts = state.split("\\.", -1);
        if (parts.length != 2 || !MessageDigest.isEqual(sign(parts[0]).getBytes(StandardCharsets.UTF_8),
                parts[1].getBytes(StandardCharsets.UTF_8))) {
            return Optional.empty();
        }
        var fields = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8).split("\\|", 5);
        if (Long.parseLong(fields[2]) < timeProvider.now().toEpochSecond()) {
            return Optional.empty();
        }
        return Optional.of(new Content(UUID.fromString(fields[0]), fields[3], UUID.fromString(fields[1]), fields[4],
                codeVerifier(state)));
    }

    /**
     * The PKCE code verifier of a state: derived from it with the secret, so nothing is stored and every instance finds it again,
     * while only the challenge (a hash) goes to the provider.
     */
    public String codeVerifier(String state) {
        return hmac(ALGORITHM, properties.stateSecret(), "pkce|" + state);
    }

    /** The tenant a state names, before it is verified (to enter the tenant that verifies it); empty if unreadable. */
    public static Optional<UUID> tenantOf(String state) {
        try {
            var payload = new String(Base64.getUrlDecoder().decode(state.split("\\.", 2)[0]), StandardCharsets.UTF_8);
            return Optional.of(UUID.fromString(payload.split("\\|", 2)[0]));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private String sign(String encoded) {
        return hmac(ALGORITHM, properties.stateSecret(), encoded);
    }

    static String hmac(String algorithm, String secret, String data) {
        try {
            var mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), algorithm));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("The state cannot be signed", e);
        }
    }
}
