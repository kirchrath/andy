package de.kirchrath.andy.platform.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.platform.config.AndyPlatformAutoConfiguration;

class AndyCryptoAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AndyPlatformAutoConfiguration.class, AndyCryptoAutoConfiguration.class));

    @Test
    void thatAMasterKeyShouldResultIntoTheEncryption() {
        // given / when / then
        runner.withPropertyValues("app.crypto.master-key=" + Base64.getEncoder().encodeToString(new byte[32]))
                .run(context -> assertThat(context).hasSingleBean(TenantEncryption.class));
    }

    @Test
    void thatNoMasterKeyShouldResultIntoNoStart() {
        // given / when / then
        runner.run(context -> assertThat(context).hasFailed()
                .getFailure().rootCause().hasMessageContaining("app.crypto.master-key is missing"));
    }
}
