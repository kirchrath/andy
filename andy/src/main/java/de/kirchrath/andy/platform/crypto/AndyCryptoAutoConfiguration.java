package de.kirchrath.andy.platform.crypto;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.api.TenantDataKeys;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.platform.config.AndyPlatformAutoConfiguration;

/** The envelope encryption of credentials; needs the master key ({@code app.crypto.master-key}) to start. */
@AutoConfiguration(after = AndyPlatformAutoConfiguration.class)
@EnableConfigurationProperties(CryptoProperties.class)
public class AndyCryptoAutoConfiguration {

    @Bean
    TenantEncryption tenantEncryption(CryptoProperties properties, TenantContext context,
            ObjectProvider<TenantDataKeys> dataKeys) {
        return new AesGcmTenantEncryption(properties, context, dataKeys);
    }
}
