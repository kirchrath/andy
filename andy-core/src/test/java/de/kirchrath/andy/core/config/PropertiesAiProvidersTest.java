package de.kirchrath.andy.core.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.core.data.entity.LifeArea;

class PropertiesAiProvidersTest {

    private final AiProperties.Provider local = new AiProperties.Provider(AiProperties.Type.OLLAMA, null, "llama3", null);

    @Test
    void thatTheProviderOfTheAreaShouldBeReturned() {
        // given
        var providers = new PropertiesAiProviders(new AiProperties(Map.of("local", local), Map.of(LifeArea.WORK, "local")));

        // when / then
        assertThat(providers.providerFor(LifeArea.WORK)).isEqualTo(local);
    }

    @Test
    void thatAnAreaWithoutProviderShouldBeRejected() {
        // given
        var providers = new PropertiesAiProviders(new AiProperties(Map.of("local", local), Map.of()));

        // when / then
        assertThatThrownBy(() -> providers.providerFor(LifeArea.WORK)).hasMessageContaining("app.ai.areas.WORK");
    }

    @Test
    void thatAnUnknownProviderShouldBeRejected() {
        // given
        var providers = new PropertiesAiProviders(new AiProperties(Map.of(), Map.of(LifeArea.WORK, "office")));

        // when / then
        assertThatThrownBy(() -> providers.providerFor(LifeArea.WORK)).hasMessageContaining("app.ai.providers.office");
    }
}
