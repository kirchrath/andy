package de.kirchrath.andy.platform.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import de.kirchrath.andy.platform.api.HostNotAllowedException;
import de.kirchrath.andy.platform.api.HostPolicy;

class PermissiveHostPolicyTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(ServerHostPolicy.class)
            .withBean(PermissiveHostPolicy.class);

    @Test
    void thatTheFlagShouldResultIntoEveryHostBeingFine() {
        // given / when / then
        runner.withPropertyValues("app.allow-private-hosts=true").run(context ->
                assertThatCode(() -> context.getBean(HostPolicy.class).check("localhost")).doesNotThrowAnyException());
    }

    @Test
    void thatOnlyTheEndToEndEnvironmentShouldAllowPlainHttp() {
        // given / when / then
        runner.withPropertyValues("app.allow-private-hosts=true").run(context -> {
            var policy = context.getBean(HostPolicy.class);
            assertThat(policy.allowsScheme("http")).isTrue();
            assertThat(policy.allowsScheme("HTTPS")).isTrue();
            assertThat(policy.allowsScheme("ftp")).isFalse();
        });
        runner.run(context -> {
            var policy = context.getBean(HostPolicy.class);
            assertThat(policy.allowsScheme("http")).isFalse();
            assertThat(policy.allowsScheme("https")).isTrue();
        });
    }

    @Test
    void thatNoFlagShouldResultIntoTheServerPolicy() {
        // given / when / then
        runner.run(context -> {
            assertThat(context).doesNotHaveBean(PermissiveHostPolicy.class);
            assertThatThrownBy(() -> context.getBean(HostPolicy.class).check("localhost"))
                    .isInstanceOf(HostNotAllowedException.class);
        });
    }
}
