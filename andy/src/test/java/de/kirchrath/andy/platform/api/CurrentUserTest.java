package de.kirchrath.andy.platform.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

class CurrentUserTest {

    private final CurrentUser currentUser = new CurrentUser();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
        currentUser.clearEventUser();
    }

    @Test
    void thatNoSignedInUserShouldResultIntoTheSystem() {
        // given / when / then
        assertThat(currentUser.id()).isEmpty();
        assertThat(currentUser.auditor()).isEqualTo(CurrentUser.SYSTEM);
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        assertThat(currentUser.id()).isEmpty();
    }

    @Test
    void thatASignedInUserShouldResultIntoItsName() {
        // given
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("owner-sub", null, List.of()));

        // when / then
        assertThat(currentUser.id()).contains("owner-sub");
        assertThat(currentUser.auditor()).isEqualTo("owner-sub");
    }

    @Test
    void thatAnEventShouldResultIntoItsUserOrNoneUntilItIsCleared() {
        // given
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("request-sub", null, List.of()));

        // when / then
        currentUser.setEventUser("event-sub");
        assertThat(currentUser.id()).contains("event-sub");
        currentUser.setEventUser(null);
        assertThat(currentUser.id()).isEmpty();
        currentUser.clearEventUser();
        assertThat(currentUser.id()).contains("request-sub");
    }
}
