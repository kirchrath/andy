package de.kirchrath.andy.platform.secrets;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.RestController;

/** The secret store and its endpoints, only in the local edition (the server edition has its secrets from the environment). */
@AutoConfiguration
@ConditionalOnProperty(prefix = "andy", name = "mode", havingValue = "local")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(RestController.class)
@Import(SecretController.class)
public class AndySecretsAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(SecretStore.class)
    SecretStore secretStore() {
        return new SecretStore();
    }
}
