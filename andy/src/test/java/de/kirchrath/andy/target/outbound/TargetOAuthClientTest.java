package de.kirchrath.andy.target.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.OAuthException;
import de.kirchrath.andy.platform.api.OAuthGateway;
import de.kirchrath.andy.platform.api.OAuthNotConfiguredException;
import de.kirchrath.andy.platform.api.OAuthProvider;
import de.kirchrath.andy.target.data.entity.TargetType;
import de.kirchrath.andy.target.exception.InvalidTargetException;
import de.kirchrath.andy.target.exception.TargetFailureException;

class TargetOAuthClientTest {

    private final OAuthGateway gateway = mock(OAuthGateway.class);
    private final TargetOAuthClient client = new TargetOAuthClient(gateway);

    @Test
    void thatEachTargetTypeShouldAskForTheScopeItWritesWith() {
        // given
        when(gateway.authorizationUrl(any(), anyString(), anyString(), isNull(), anyString())).thenReturn(URI.create("https://g/auth"));

        // when / then
        assertThat(client.authorizationUrl(TargetType.GOOGLE_CALENDAR, "st", "v")).isEqualTo(URI.create("https://g/auth"));
        client.authorizationUrl(TargetType.GOOGLE_TASKS, "st", "v");
        org.mockito.Mockito.verify(gateway).authorizationUrl(OAuthProvider.GOOGLE, "https://www.googleapis.com/auth/calendar.events",
                "st", null, "v");
        org.mockito.Mockito.verify(gateway).authorizationUrl(OAuthProvider.GOOGLE, "https://www.googleapis.com/auth/tasks", "st", null, "v");
    }

    @Test
    void thatTokensShouldComeFromTheGatewayAndItsFailuresShouldBeThoseOfATarget() {
        // given
        when(gateway.refreshToken(OAuthProvider.GOOGLE, "code", "v")).thenReturn("refresh");
        when(gateway.accessToken(OAuthProvider.GOOGLE, "refresh")).thenReturn("access");

        // when / then
        assertThat(client.refreshToken("code", "v")).isEqualTo("refresh");
        assertThat(client.accessToken("refresh")).isEqualTo("access");
        when(gateway.refreshToken(eq(OAuthProvider.GOOGLE), anyString(), anyString())).thenThrow(new OAuthException("refused", true));
        when(gateway.accessToken(eq(OAuthProvider.GOOGLE), anyString())).thenThrow(new OAuthException("refused", true));
        assertThatThrownBy(() -> client.refreshToken("x", "v")).isInstanceOfSatisfying(TargetFailureException.class,
                e -> assertThat(e.isAuthentication()).isTrue());
        assertThatThrownBy(() -> client.accessToken("x")).isInstanceOfSatisfying(TargetFailureException.class,
                e -> assertThat(e.isAuthentication()).isTrue());
    }

    @Test
    void thatAProviderThatIsNotConfiguredShouldMakeAnInvalidTarget() {
        // given
        var notConfigured = new OAuthNotConfiguredException(OAuthProvider.GOOGLE);
        when(gateway.authorizationUrl(any(), anyString(), anyString(), any(), anyString())).thenThrow(notConfigured);
        when(gateway.refreshToken(any(), anyString(), anyString())).thenThrow(notConfigured);
        when(gateway.accessToken(any(), anyString())).thenThrow(notConfigured);

        // when / then
        assertThatThrownBy(() -> client.authorizationUrl(TargetType.GOOGLE_TASKS, "st", "v")).isInstanceOf(InvalidTargetException.class);
        assertThatThrownBy(() -> client.refreshToken("c", "v")).isInstanceOf(InvalidTargetException.class);
        assertThatThrownBy(() -> client.accessToken("r")).isInstanceOf(InvalidTargetException.class);
    }
}
