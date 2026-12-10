package de.kirchrath.andy.admin.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class SecurityConfigTest {

    private static Jwt jwt(Map<String, Object> claims) {
        var builder = Jwt.withTokenValue("token").header("alg", "none").issuedAt(Instant.now()).subject("operator");
        claims.forEach(builder::claim);
        return builder.build();
    }

    @Test
    void thatTheRealmRolesShouldResultIntoRoleAuthorities() {
        // given
        var jwt = jwt(Map.of("realm_access", Map.of("roles", List.of("operator", "offline_access"))));

        // when
        var authentication = SecurityConfig.realmRolesConverter().convert(jwt);

        // then
        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_operator", "ROLE_offline_access");
    }

    @Test
    void thatATokenWithoutRealmAccessShouldResultIntoNoAuthorities() {
        // given / when / then
        assertThat(SecurityConfig.realmRoles(jwt(Map.of("scope", "openid")))).isEmpty();
    }

    @Test
    void thatRealmAccessWithoutRolesShouldResultIntoNoAuthorities() {
        // given / when / then
        assertThat(SecurityConfig.realmRoles(jwt(Map.of("realm_access", Map.of())))).isEmpty();
    }
}
