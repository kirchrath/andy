package de.kirchrath.andy.platform.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;


class PropertiesAiProvidersTest {

    private final AiProvider local = new AiProvider(AiProvider.Type.OLLAMA, null, "llama3", null);

    @Test
    void thatTheProviderOfTheAreaShouldBeReturned() {
        // given
        var providers = new PropertiesAiProviders(new AiProperties(Map.of("local", local), Map.of("WORK", "local")));

        // when / then
        assertThat(providers.providerFor("WORK")).isEqualTo(local);
    }

    @Test
    void thatAnAreaWithoutProviderShouldBeRejected() {
        // given
        var providers = new PropertiesAiProviders(new AiProperties(Map.of("local", local), Map.of()));

        // when / then
        assertThatThrownBy(() -> providers.providerFor("WORK")).hasMessageContaining("app.ai.areas.WORK");
    }

    @Test
    void thatAnUnknownProviderShouldBeRejected() {
        // given
        var providers = new PropertiesAiProviders(new AiProperties(Map.of(), Map.of("WORK", "office")));

        // when / then
        assertThatThrownBy(() -> providers.providerFor("WORK")).hasMessageContaining("app.ai.providers.office");
    }

    @Test
    void thatTheServerEditionShouldConsiderEveryAreaConfigured() {
        // given
        var providers = new PropertiesAiProviders(new AiProperties(Map.of(), Map.of()));

        // when / then
        assertThat(providers.isConfigured("WORK")).isTrue();
    }

    @Test
    void thatAreasFromEnvironmentVariablesInLowerCaseShouldBeFound() {
        // given
        var properties = new AiProperties(Map.of("local", local), Map.of("work", "local"));

        // when / then
        assertThat(properties.areas()).containsOnlyKeys("WORK");
        assertThat(new PropertiesAiProviders(properties).providerFor("WORK")).isEqualTo(local);
    }
}
