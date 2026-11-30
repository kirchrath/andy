package de.kirchrath.andy.core.services;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.core.data.entity.LifeArea;
import de.kirchrath.andy.platform.secrets.SecretStore;

class AiSecretsTest {

    @Test
    void thatTheKeyOfAnAreaShouldBeTheSecretNamedAfterIt() {
        // given
        var store = new SecretStore();
        store.put("ai.WORK", "key");
        var secrets = new AiSecrets(store);

        // when / then
        assertThat(secrets.apiKey(LifeArea.WORK)).contains("key");
        assertThat(secrets.apiKey(LifeArea.PERSONAL)).isEmpty();
    }
}
