package de.kirchrath.andy.member;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import de.kirchrath.andy.member.config.KeycloakConfig;
import de.kirchrath.andy.member.config.MemberWebConfig;
import de.kirchrath.andy.member.inbound.MemberController;

class MemberServerEditionTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(KeycloakConfig.class, MemberWebConfig.class, MemberController.class);

    @Test
    void thatTheLocalEditionShouldResultIntoNoMembersAndNoKeycloak() {
        // given / when / then
        runner.withPropertyValues("andy.mode=local").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(MemberController.class);
            assertThat(context).doesNotHaveBean(MemberWebConfig.class);
            assertThat(context).doesNotHaveBean(KeycloakConfig.class);
        });
    }
}
