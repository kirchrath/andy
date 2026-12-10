package de.kirchrath.andy.platform.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;

class OAuthGatewayTest {

    private static OAuthGateway gateway() {
        return new OAuthGateway(new OAuthProperties("https://andy.test/cb", "s", Duration.ofMinutes(1),
                Map.of()), provider -> java.util.Optional.of(new OAuthApplications.OAuthApplication("id", "secret")));
    }

    @Test
    void thatWithoutConfiguredAddressesTheOnesOfTheProviderShouldBeUsed() {
        // given
        var gateway = new OAuthGateway(new OAuthProperties("https://andy.test/cb", "s", Duration.ofMinutes(1), null),
                provider -> java.util.Optional.of(new OAuthApplications.OAuthApplication("id", null)));

        // when / then
        assertThat(gateway.authorizationUrl(OAuthProvider.GOOGLE, "scope", "st", null, "verifier").toString())
                .startsWith("https://accounts.google.com/o/oauth2/v2/auth?");
    }

    @Test
    void thatTheLoginHintShouldBePartOfTheConsentAddressOnlyIfThereIsOne() {
        // when
        var with = gateway().authorizationUrl(OAuthProvider.GOOGLE, "scope", "st", "me@example.org", "verifier").toString();
        var without = gateway().authorizationUrl(OAuthProvider.GOOGLE, "scope", "st", null, "verifier").toString();

        // then
        assertThat(with).contains("login_hint=me%40example.org");
        assertThat(without).contains("client_id=id", "state=st").doesNotContain("login_hint");
    }

    @Test
    void thatAnUnknownDigestShouldResultIntoAnIllegalState() {
        // when / then
        assertThatThrownBy(() -> OAuthGateway.digest("nope", "v")).isInstanceOf(IllegalStateException.class);
    }
}
