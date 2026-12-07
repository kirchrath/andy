package de.kirchrath.andy.platform.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import de.kirchrath.andy.platform.api.TenantMemberships;
import de.kirchrath.andy.platform.api.TenantRole;

class TenantMembershipsTest {

    private static final UUID TENANT = UUID.fromString("0f8fad5b-d9cb-469f-a165-70867728950e");
    private final JwtTenantMemberships memberships = new JwtTenantMemberships("andy_tenants");

    @Test
    void thatATokenWithTheTenantShouldResultIntoItsRole() {
        // given
        var token = token(Map.of("andy_tenants", List.of(
                "not a membership",
                Map.of("id", UUID.randomUUID().toString(), "role", "OWNER"),
                Map.of("id", TENANT.toString(), "role", "MEMBER"))));

        // when / then
        assertThat(memberships.roleIn(token, TENANT)).contains(TenantRole.MEMBER);
    }

    @Test
    void thatAnUnknownRoleShouldResultIntoNoMembership() {
        // given
        var token = token(Map.of("andy_tenants", List.of(Map.of("id", TENANT.toString(), "role", "owner"))));

        // when / then
        assertThat(memberships.roleIn(token, TENANT)).isEmpty();
    }

    @Test
    void thatATokenWithoutOrWithAnInvalidClaimShouldResultIntoNoMembership() {
        // given / when / then
        assertThat(memberships.roleIn(token(Map.of("other", "x")), TENANT)).isEmpty();
        assertThat(memberships.roleIn(token(Map.of("andy_tenants", "x")), TENANT)).isEmpty();
    }

    @Test
    void thatAnotherPrincipalShouldResultIntoNoMembershipOnTheServerAndOwnerLocally() {
        // given
        var principal = UsernamePasswordAuthenticationToken.authenticated("local", null, List.of());

        // when / then
        assertThat(memberships.roleIn(principal, TENANT)).isEmpty();
        assertThat(new LocalTenantMemberships().roleIn(principal, TENANT)).contains(TenantRole.OWNER);
    }

    private static JwtAuthenticationToken token(Map<String, Object> claims) {
        var jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user").claims(map -> map.putAll(claims))
                .issuedAt(Instant.now()).build();
        return new JwtAuthenticationToken(jwt);
    }
}
