package de.kirchrath.andy.source.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import de.kirchrath.andy.source.exception.InvalidSourceHostException;

class ServerSourceHostPolicyTest {

    private static final Map<String, String> HOSTS = Map.of(
            "mail.example.org", "93.184.216.34",
            "loopback.example.org", "127.0.0.1",
            "private.example.org", "10.0.0.7",
            "link.example.org", "169.254.169.254",
            "any.example.org", "0.0.0.0",
            "multicast.example.org", "224.0.0.1",
            "unique.example.org", "fd00::1",
            "ipv6.example.org", "2001:db8::1");

    private final ServerSourceHostPolicy policy = new ServerSourceHostPolicy(ServerSourceHostPolicyTest::resolve);

    @ParameterizedTest
    @ValueSource(strings = {"mail.example.org", "ipv6.example.org"})
    void thatAPublicHostShouldResultIntoNoError(String host) {
        // given / when / then
        assertThatCode(() -> policy.check(host)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"loopback.example.org", "private.example.org", "link.example.org", "any.example.org",
        "multicast.example.org", "unique.example.org", "unknown.example.org", "mixed.example.org"})
    void thatAHostThatIsNotPublicOrUnknownShouldResultIntoAnError(String host) {
        // given / when / then
        assertThatThrownBy(() -> policy.check(host)).isInstanceOf(InvalidSourceHostException.class);
    }

    @Test
    void thatTheDefaultResolverShouldResultIntoTheAddressesOfTheHost() {
        // given
        var defaultPolicy = new ServerSourceHostPolicy();

        // when / then
        assertThatThrownBy(() -> defaultPolicy.check("localhost"))
                .isInstanceOf(InvalidSourceHostException.class)
                .hasMessageContaining("not public");
    }

    @Test
    void thatTheLocalEditionShouldResultIntoEveryHostBeingFineAndTheServerEditionIntoTheServerPolicy() {
        // given
        var runner = new ApplicationContextRunner()
                .withUserConfiguration(LocalSourceHostPolicy.class, ServerSourceHostPolicy.class);

        // when / then
        runner.withPropertyValues("andy.mode=local").run(context -> {
            assertThat(context).hasSingleBean(SourceHostPolicy.class).hasSingleBean(LocalSourceHostPolicy.class);
            assertThatCode(() -> context.getBean(SourceHostPolicy.class).check("localhost")).doesNotThrowAnyException();
        });
        runner.run(context -> assertThat(context).hasSingleBean(ServerSourceHostPolicy.class));
    }

    private static InetAddress[] resolve(String host) throws UnknownHostException {
        if ("mixed.example.org".equals(host)) {
            return new InetAddress[] {InetAddress.getByName(HOSTS.get("mail.example.org")),
                InetAddress.getByName("192.168.1.1")};
        }
        var address = HOSTS.get(host);
        if (address == null) {
            throw new UnknownHostException(host);
        }
        return new InetAddress[] {InetAddress.getByName(address)};
    }
}
