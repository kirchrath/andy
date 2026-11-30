package de.kirchrath.andy.mail.services;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.secrets.SecretStore;

class MailSecretsTest {

    @Test
    void thatThePasswordOfAnAccountShouldBeTheSecretNamedAfterIt() {
        // given
        var store = new SecretStore();
        store.put("mail.work", "pw");
        var secrets = new MailSecrets(store);

        // when / then
        assertThat(secrets.password("work")).contains("pw");
        assertThat(secrets.password("other")).isEmpty();
    }
}
