package de.kirchrath.andy.core.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.core.config.AiProperties;
import de.kirchrath.andy.core.data.entity.AiProviderType;
import de.kirchrath.andy.core.data.entity.AiSetting;
import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.core.data.repository.AiSettingRepository;
import de.kirchrath.andy.core.exception.AiNotConfiguredException;

class DatabaseAiProvidersTest {

    private final AiSettingRepository repository = mock(AiSettingRepository.class);
    private final AiSecrets secrets = mock(AiSecrets.class);
    private final DatabaseAiProviders providers = new DatabaseAiProviders(repository, secrets);

    private void setting(AiProviderType type, String baseUrl) {
        when(repository.findByArea(LifeArea.WORK))
                .thenReturn(Optional.of(AiSetting.builder().area(LifeArea.WORK).type(type).baseUrl(baseUrl).model("m").build()));
    }

    @Test
    void thatAnOllamaSettingShouldResultIntoAProviderWithoutKey() {
        // given
        setting(AiProviderType.OLLAMA, "http://ollama:11434");
        when(secrets.apiKey(LifeArea.WORK)).thenReturn(Optional.empty());

        // when
        var provider = providers.providerFor(LifeArea.WORK);

        // then
        assertThat(provider).isEqualTo(
                new AiProperties.Provider(AiProperties.Type.OLLAMA, "http://ollama:11434", "m", null));
    }

    @Test
    void thatACloudSettingWithKeyShouldResultIntoAProviderWithKey() {
        // given
        setting(AiProviderType.ANTHROPIC, null);
        when(secrets.apiKey(LifeArea.WORK)).thenReturn(Optional.of("key"));

        // when / then
        assertThat(providers.providerFor(LifeArea.WORK))
                .isEqualTo(new AiProperties.Provider(AiProperties.Type.ANTHROPIC, null, "m", "key"));
    }

    @Test
    void thatACloudSettingWithoutKeyShouldBeRejected() {
        // given
        setting(AiProviderType.OPENAI, null);
        when(secrets.apiKey(LifeArea.WORK)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> providers.providerFor(LifeArea.WORK))
                .isInstanceOf(AiNotConfiguredException.class)
                .hasMessageContaining("API key");
    }

    @Test
    void thatAnAreaWithoutSettingShouldBeRejected() {
        // given
        when(repository.findByArea(LifeArea.PERSONAL)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> providers.providerFor(LifeArea.PERSONAL)).isInstanceOf(AiNotConfiguredException.class);
    }

    @Test
    void thatAnAreaShouldBeConfiguredWithAnOllamaSettingOrACloudSettingWithKeyOnly() {
        // given
        setting(AiProviderType.OLLAMA, null);
        when(secrets.apiKey(LifeArea.WORK)).thenReturn(Optional.empty());
        when(repository.findByArea(LifeArea.PERSONAL)).thenReturn(Optional.empty());

        // when / then
        assertThat(providers.isConfigured(LifeArea.WORK)).isTrue();
        assertThat(providers.isConfigured(LifeArea.PERSONAL)).isFalse();

        // given
        setting(AiProviderType.OPENAI, null);

        // when / then
        assertThat(providers.isConfigured(LifeArea.WORK)).isFalse();
        when(secrets.apiKey(LifeArea.WORK)).thenReturn(Optional.of("key"));
        assertThat(providers.isConfigured(LifeArea.WORK)).isTrue();
    }
}
