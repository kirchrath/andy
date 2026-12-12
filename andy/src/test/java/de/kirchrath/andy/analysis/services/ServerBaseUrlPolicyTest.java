package de.kirchrath.andy.analysis.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;
import de.kirchrath.andy.analysis.exception.InvalidBaseUrlException;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantLimits;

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

    private final TenantContext context = new TenantContext("public");
    private final ServerBaseUrlPolicy policy = new ServerBaseUrlPolicy(limits(false), context, ServerBaseUrlPolicyTest::resolve);
    private final ServerBaseUrlPolicy ollamaPolicy = new ServerBaseUrlPolicy(limits(true), context, ServerBaseUrlPolicyTest::resolve);

    /** The limits of every tenant: the operator allows Ollama or not. */
    static TenantLimits limits(boolean ollamaAllowed) {
        return new TenantLimits() {
            @Override
            public Optional<Long> maxFileSizeBytes(UUID tenantId) {
                return Optional.empty();
            }

            @Override
            public boolean ollamaAllowed(UUID tenantId) {
                return ollamaAllowed;
            }
        };
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://ai.example.org", "https://ai.example.org:8443/v1", "HTTPS://ipv6.example.org"})
    void thatAPublicHttpsAddressShouldResultIntoNoError(String baseUrl) {
        // given / when / then
        assertThatCode(() -> policy.check(AiProviderType.OPENAI, baseUrl)).doesNotThrowAnyException();
    }

    @Test
    void thatOllamaWithoutThePermissionOfTheOperatorShouldResultIntoAnError() {
        // given / when / then
        try (var ignored = context.enterTenant(UUID.randomUUID())) {
            assertThatThrownBy(() -> policy.check(AiProviderType.OLLAMA, "https://ai.example.org"))
                    .isInstanceOf(InvalidBaseUrlException.class).hasMessageContaining("not enabled");
            assertThat(policy.ollamaAllowed()).isFalse();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:11434", "https://private.example.org", "http://10.0.0.7:11434", "https://ai.example.org"})
    void thatOllamaWithThePermissionOfTheOperatorShouldResultIntoEveryHttpAddressBeingFine(String baseUrl) {
        // given / when / then
        try (var ignored = context.enterTenant(UUID.randomUUID())) {
            assertThatCode(() -> ollamaPolicy.check(AiProviderType.OLLAMA, baseUrl)).doesNotThrowAnyException();
            assertThat(ollamaPolicy.ollamaAllowed()).isTrue();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"ftp://nas:11434", "http://user:secret@nas:11434", "http:///path", "no url at all"})
    void thatOllamaWithAnAddressThatIsNoHttpAddressShouldResultIntoAnError(String baseUrl) {
        // given / when / then
        try (var ignored = context.enterTenant(UUID.randomUUID())) {
            assertThatThrownBy(() -> ollamaPolicy.check(AiProviderType.OLLAMA, baseUrl)).isInstanceOf(InvalidBaseUrlException.class);
        }
    }

    @Test
    void thatNoAddressShouldResultIntoThePublicApiOfAnthropicAndOpenAiButNotOllamaEvenWhenAllowed() {
        // given / when / then
        assertThatCode(() -> policy.check(AiProviderType.ANTHROPIC, null)).doesNotThrowAnyException();
        assertThatCode(() -> policy.check(AiProviderType.OPENAI, null)).doesNotThrowAnyException();
        try (var ignored = context.enterTenant(UUID.randomUUID())) {
            assertThatThrownBy(() -> ollamaPolicy.check(AiProviderType.OLLAMA, null)).isInstanceOf(InvalidBaseUrlException.class);
        }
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
        var defaultPolicy = new ServerBaseUrlPolicy(limits(false), context);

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
