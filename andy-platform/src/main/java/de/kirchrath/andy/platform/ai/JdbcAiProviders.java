package de.kirchrath.andy.platform.ai;

import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

import de.kirchrath.andy.platform.secrets.SecretStore;

/**
 * The providers the user chose in the application (local edition). The choice lives in the shared schema {@value #TABLE}
 * (written by andy-core, read by every service that asks a model); the API key comes from the secret store under the name
 * {@value #SECRET_PREFIX}&lt;area&gt;.
 */
public class JdbcAiProviders implements AiProviders {

    public static final String SECRET_PREFIX = "ai.";
    static final String TABLE = "andy_ai.ai_setting";

    private final JdbcClient jdbcClient;
    private final SecretStore secretStore;

    public JdbcAiProviders(JdbcClient jdbcClient, SecretStore secretStore) {
        this.jdbcClient = jdbcClient;
        this.secretStore = secretStore;
    }

    @Override
    public AiProvider providerFor(String area) {
        var setting = find(area)
                .orElseThrow(() -> new NoAiProviderException("No AI provider chosen for life area " + area));
        var apiKey = secretStore.get(SECRET_PREFIX + area);
        if (setting.type() != AiProvider.Type.OLLAMA && apiKey.isEmpty()) {
            throw new NoAiProviderException("No API key for the AI provider of life area " + area);
        }
        return new AiProvider(setting.type(), setting.baseUrl(), setting.model(), apiKey.orElse(null));
    }

    @Override
    public boolean isConfigured(String area) {
        try {
            providerFor(area);
            return true;
        } catch (NoAiProviderException exception) {
            return false;
        }
    }

    private Optional<AiProvider> find(String area) {
        try {
            return jdbcClient.sql("SELECT type, base_url, model FROM " + TABLE + " WHERE area = :area")
                    .param("area", area)
                    .query((rs, rowNum) -> new AiProvider(
                            AiProvider.Type.valueOf(rs.getString("type")), rs.getString("base_url"), rs.getString("model"), null))
                    .optional();
        } catch (DataAccessException exception) {
            // The table is created by andy-core; a service that starts first just has no provider yet.
            return Optional.empty();
        }
    }
}
