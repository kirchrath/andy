package de.kirchrath.andy.source.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.TimeProvider;
import de.kirchrath.andy.source.config.SourceOAuthProperties;

class OAuthStateTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-08T10:00:00Z");

    private final TimeProvider timeProvider = mock(TimeProvider.class);
    private final OAuthState state = new OAuthState(
            new SourceOAuthProperties("https://x/cb", "secret", Duration.ofMinutes(10), Map.of()), timeProvider);

    @Test
    void thatAStateShouldBeVerifiedWithinItsValidity() {
        // given
        when(timeProvider.now()).thenReturn(NOW);
        var tenant = UUID.randomUUID();
        var source = UUID.randomUUID();
        var created = state.create(tenant, source, "me|you");

        // when
        when(timeProvider.now()).thenReturn(NOW.plusMinutes(9));

        // then
        assertThat(state.verify(created)).contains(new OAuthState.Content(tenant, source, "me|you"));
        assertThat(OAuthState.tenantOf(created)).contains(tenant);
    }

    @Test
    void thatAnOldChangedOrForeignStateShouldNotBeVerified() {
        // given
        when(timeProvider.now()).thenReturn(NOW);
        var created = state.create(UUID.randomUUID(), UUID.randomUUID(), "me");
        var other = new OAuthState(new SourceOAuthProperties("https://x/cb", "other", Duration.ofMinutes(10), Map.of()),
                timeProvider);
        var withoutSecret = new OAuthState(new SourceOAuthProperties("https://x/cb", null, Duration.ofMinutes(10), Map.of()),
                timeProvider);
        var forged = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("a|b".getBytes());

        // when / then
        assertThat(other.verify(created)).isEmpty();
        assertThat(withoutSecret.verify(created)).isEmpty();
        assertThat(state.verify(null)).isEmpty();
        assertThat(state.verify("no dot")).isEmpty();
        assertThat(state.verify("a.b.c")).isEmpty();
        assertThat(state.verify(created.substring(0, created.indexOf('.')) + "x" + created.substring(created.indexOf('.'))))
                .isEmpty();
        assertThat(state.verify(forged + "." + forged)).isEmpty();
        when(timeProvider.now()).thenReturn(NOW.plusMinutes(11));
        assertThat(state.verify(created)).isEmpty();
    }

    @Test
    void thatAnUnknownSigningAlgorithmShouldResultIntoAnError() {
        // when / then
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> OAuthState.hmac("Nope", "secret", "data"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void thatTheTenantOfAnUnreadableStateShouldBeEmpty() {
        // when / then
        assertThat(OAuthState.tenantOf("%%%")).isEmpty();
        assertThat(OAuthState.tenantOf("bm90LWEtdXVpZA.x")).isEmpty();
    }
}
