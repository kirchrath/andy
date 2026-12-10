package de.kirchrath.andy.analysis.services;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;
import de.kirchrath.andy.analysis.exception.InvalidBaseUrlException;

class ServerBaseUrlPolicyTest {

    private static final Map<String, String> HOSTS = Map.of(
            "ai.example.org", "93.184.216.34",
            "mixed.example.org", "93.184.216.35",
            "loopback.example.org", "127.0.0.1",
            "private.example.org", "10.0.0.7",
            "link.example.org", "169.254.169.254",
            "any.example.org", "0.0.0.0",
            "multicast.example.org", "224.0.0.1",
            "unique.example.org", "fd00::1",
            "ipv6.example.org", "2001:db8::1");

    private final ServerBaseUrlPolicy policy = new ServerBaseUrlPolicy(ServerBaseUrlPolicyTest::resolve);

    @ParameterizedTest
    @ValueSource(strings = {"https://ai.example.org", "https://ai.example.org:8443/v1", "HTTPS://ipv6.example.org"})
    void thatAPublicHttpsAddressShouldResultIntoNoError(String baseUrl) {
        // given / when / then
        assertThatCode(() -> policy.check(AiProviderType.OPENAI, baseUrl)).doesNotThrowAnyException();
        assertThatCode(() -> policy.check(AiProviderType.OLLAMA, baseUrl)).doesNotThrowAnyException();
    }

    @Test
    void thatNoAddressShouldResultIntoThePublicApiOfAnthropicAndOpenAiButNotOllama() {
        // given / when / then
        assertThatCode(() -> policy.check(AiProviderType.ANTHROPIC, null)).doesNotThrowAnyException();
        assertThatCode(() -> policy.check(AiProviderType.OPENAI, null)).doesNotThrowAnyException();
        assertThatThrownBy(() -> policy.check(AiProviderType.OLLAMA, null)).isInstanceOf(InvalidBaseUrlException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "http://ai.example.org", "https://user:secret@ai.example.org", "https:///path", "no url at all", "ftp://ai.example.org",
        "https://loopback.example.org", "https://private.example.org", "https://link.example.org",
        "https://any.example.org", "https://multicast.example.org", "https://unique.example.org",
        "https://unknown.example.org", "https://mixed.example.org"
    })
    void thatAnAddressThatIsNotPublicHttpsShouldResultIntoAnError(String baseUrl) {
        // given / when / then
        assertThatThrownBy(() -> policy.check(AiProviderType.OPENAI, baseUrl)).isInstanceOf(InvalidBaseUrlException.class);
    }

    @Test
    void thatTheDefaultResolverShouldResultIntoTheAddressesOfTheHost() {
        // given
        var defaultPolicy = new ServerBaseUrlPolicy();

        // when / then
        assertThatThrownBy(() -> defaultPolicy.check(AiProviderType.OPENAI, "https://localhost"))
                .isInstanceOf(InvalidBaseUrlException.class)
                .hasMessageContaining("not public");
    }

    private static InetAddress[] resolve(String host) throws UnknownHostException {
        if ("mixed.example.org".equals(host)) {
            return new InetAddress[] {InetAddress.getByName(HOSTS.get(host)), InetAddress.getByName("192.168.1.1")};
        }
        var address = HOSTS.get(host);
        if (address == null) {
            throw new UnknownHostException(host);
        }
        return new InetAddress[] {InetAddress.getByName(address)};
    }
}
