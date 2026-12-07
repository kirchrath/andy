package de.kirchrath.andy.admin.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class CurrentUserTest {

    private final CurrentUser currentUser = new CurrentUser();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void thatNoSignedInUserShouldResultIntoTheSystem() {
        // given
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("someone", null));

        // when / then
        assertThat(currentUser.id()).isEmpty();
        assertThat(currentUser.auditor()).isEqualTo(CurrentUser.SYSTEM);
    }

    @Test
    void thatASignedInUserShouldResultIntoItsSub() {
        // given
        signIn("operator-sub");

        // when / then
        assertThat(currentUser.id()).contains("operator-sub");
        assertThat(currentUser.auditor()).isEqualTo("operator-sub");
    }

    @Test
    void thatTheWorkOfAnEventShouldResultIntoItsUserAndAfterwardsIntoThePreviousOne() {
        // given
        signIn("operator-sub");
        var seen = new ArrayList<Optional<String>>();

        // when
        currentUser.runAs("owner-sub", () -> {
            seen.add(currentUser.id());
            currentUser.runAs(null, () -> seen.add(currentUser.id()));
            seen.add(currentUser.id());
        });
        seen.add(currentUser.id());

        // then
        assertThat(seen).containsExactly(Optional.of("owner-sub"), Optional.empty(), Optional.of("owner-sub"),
                Optional.of("operator-sub"));
    }

    private static void signIn(String sub) {
        var jwt = new Jwt("token", Instant.now(), Instant.now().plusSeconds(60), Map.of("alg", "none"),
                Map.of("sub", sub));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    }
}
