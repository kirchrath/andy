package de.kirchrath.andy.platform.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import de.kirchrath.andy.platform.secrets.SecretStore;

@Testcontainers
class JdbcAiProvidersTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:18.7"));

    private JdbcClient jdbcClient;
    private final SecretStore secrets = new SecretStore();
    private JdbcAiProviders providers;

    @BeforeEach
    void setUp() {
        jdbcClient = JdbcClient.create(new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));
        jdbcClient.sql("DROP SCHEMA IF EXISTS andy_ai CASCADE").update();
        providers = new JdbcAiProviders(jdbcClient, secrets);
    }

    private void createTable() {
        jdbcClient.sql("CREATE SCHEMA andy_ai").update();
        jdbcClient.sql("CREATE TABLE andy_ai.ai_setting (area TEXT PRIMARY KEY, type TEXT NOT NULL, base_url TEXT, model TEXT NOT NULL)")
                .update();
    }

    private void choose(String area, String type, String baseUrl, String model) {
        jdbcClient.sql("INSERT INTO andy_ai.ai_setting VALUES (:area, :type, :baseUrl, :model)")
                .param("area", area).param("type", type).param("baseUrl", baseUrl).param("model", model).update();
    }

    @Test
    void givenAnOllamaSetting_whenAskingForTheProvider_thenItNeedsNoApiKey() {
        // given
        createTable();
        choose("WORK", "OLLAMA", "http://ollama:11434", "llama3");

        // when / then
        assertThat(providers.providerFor("WORK"))
                .isEqualTo(new AiProvider(AiProvider.Type.OLLAMA, "http://ollama:11434", "llama3", null));
        assertThat(providers.isConfigured("WORK")).isTrue();
    }

    @Test
    void givenACloudSettingWithApiKey_whenAskingForTheProvider_thenTheKeyOfTheAreaIsUsed() {
        // given
        createTable();
        choose("PERSONAL", "ANTHROPIC", null, "claude");
        secrets.put("ai.PERSONAL", "key");
        secrets.put("ai.WORK", "other");

        // when / then
        assertThat(providers.providerFor("PERSONAL"))
                .isEqualTo(new AiProvider(AiProvider.Type.ANTHROPIC, null, "claude", "key"));
    }

    @Test
    void givenACloudSettingWithoutApiKey_whenAskingForTheProvider_thenTheAreaIsNotConfigured() {
        // given
        createTable();
        choose("PERSONAL", "OPENAI", null, "gpt");

        // when / then
        assertThatThrownBy(() -> providers.providerFor("PERSONAL"))
                .isInstanceOf(NoAiProviderException.class).hasMessageContaining("API key");
        assertThat(providers.isConfigured("PERSONAL")).isFalse();
    }

    @Test
    void givenNoSettingForTheArea_whenAskingForTheProvider_thenTheAreaIsNotConfigured() {
        // given
        createTable();

        // when / then
        assertThatThrownBy(() -> providers.providerFor("WORK"))
                .isInstanceOf(NoAiProviderException.class).hasMessageContaining("WORK");
        assertThat(providers.isConfigured("WORK")).isFalse();
    }

    @Test
    void givenAndyCoreHasNotCreatedTheTableYet_whenAskingForTheProvider_thenTheAreaIsNotConfigured() {
        // given: no schema

        // when / then
        assertThat(providers.isConfigured("WORK")).isFalse();
    }
}
