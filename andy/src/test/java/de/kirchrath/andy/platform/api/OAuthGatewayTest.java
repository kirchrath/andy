package de.kirchrath.andy.platform.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;

class OAuthGatewayTest {

    private static OAuthGateway gateway() {
        return new OAuthGateway(new OAuthProperties("https://andy.test/cb", "s", Duration.ofMinutes(1),
                Map.of("google", new OAuthProperties.Provider("id", "secret", null, null, null, null))));
    }

    @Test
    void thatTheLoginHintShouldBePartOfTheConsentAddressOnlyIfThereIsOne() {
        // when
        var with = gateway().authorizationUrl(OAuthProvider.GOOGLE, "scope", "st", "me@example.org").toString();
        var without = gateway().authorizationUrl(OAuthProvider.GOOGLE, "scope", "st", null).toString();

        // then
        assertThat(with).contains("login_hint=me%40example.org");
        assertThat(without).contains("client_id=id", "state=st").doesNotContain("login_hint");
    }
}
